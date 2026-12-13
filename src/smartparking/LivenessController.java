package smartparking;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Demonstrates the circular-wait risk created by opposite lock ordering,
 * then demonstrates prevention through timed acquisition and one global order.
 * The test never intentionally leaves a permanent deadlock behind.
 */
public class LivenessController {
    private final ReentrantLock lockA;
    private final ReentrantLock lockB;
    private final ConcurrencyMonitor monitor;

    public LivenessController(ConcurrencyMonitor monitor) {
        this.monitor = monitor;
        // These are the actual locks used by the application:
        // operationLock protects the entry queue; eventLogLock protects the shared event log.
        this.lockA = monitor.getOperationLock();
        this.lockB = monitor.getEventLogLock();
    }

    public String runLockOrderingTest() {
        CountDownLatch firstLocksHeld = new CountDownLatch(2);
        CountDownLatch attemptSecondLock = new CountDownLatch(1);
        CountDownLatch bothSecondAttemptsFinished = new CountDownLatch(2);
        AtomicInteger timedOutOnSecondLock = new AtomicInteger();
        AtomicBoolean workersCompleted = new AtomicBoolean(true);

        Thread t1 = new Thread(() -> attemptOppositeOrder(lockA, lockB,
                firstLocksHeld, attemptSecondLock, bothSecondAttemptsFinished, timedOutOnSecondLock, workersCompleted),
                "Liveness-T1-A-then-B");
        Thread t2 = new Thread(() -> attemptOppositeOrder(lockB, lockA,
                firstLocksHeld, attemptSecondLock, bothSecondAttemptsFinished, timedOutOnSecondLock, workersCompleted),
                "Liveness-T2-B-then-A");

        t1.start();
        t2.start();
        boolean riskDetected = false;
        try {
            if (!firstLocksHeld.await(2, TimeUnit.SECONDS)) {
                workersCompleted.set(false);
            } else {
                // One worker holds the entry-queue lock and the other holds the event-log lock.
                // Each is about to request the other application's real lock.
                riskDetected = true;
            }
            attemptSecondLock.countDown();
            t1.join(1500L);
            t2.join(1500L);
            if (t1.isAlive() || t2.isAlive()) {
                workersCompleted.set(false);
                t1.interrupt();
                t2.interrupt();
                t1.join(500L);
                t2.join(500L);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            workersCompleted.set(false);
            attemptSecondLock.countDown();
            t1.interrupt();
            t2.interrupt();
        }

        boolean opposingOrderTerminated = !t1.isAlive() && !t2.isAlive();
        boolean boundedAvoidanceWorked = timedOutOnSecondLock.get() == 2;
        boolean orderedRunWorked = runConsistentOrderTest();
        boolean passed = workersCompleted.get() && opposingOrderTerminated
                && riskDetected && boundedAvoidanceWorked && orderedRunWorked;

        String detail;
        if (passed) {
            detail = "Actual application locks (entry-queue operation lock and event-log lock): "
                    + "opposite order exposed circular-wait risk; timed tryLock prevented permanent deadlock; "
                    + "both workers then completed with operationLock -> eventLogLock ordering.";
        } else {
            detail = "Liveness demonstration failed: a worker did not terminate or an expected "
                    + "timeout/consistent-order check did not complete.";
        }
        monitor.recordLivenessOutcome(passed, riskDetected && boundedAvoidanceWorked, detail);
        return monitor.getLastLivenessStatus();
    }

    private void attemptOppositeOrder(ReentrantLock first, ReentrantLock second,
                                      CountDownLatch firstLocksHeld, CountDownLatch attemptSecondLock,
                                      CountDownLatch bothSecondAttemptsFinished, AtomicInteger timedOutOnSecondLock, AtomicBoolean workersCompleted) {
        boolean firstAcquired = false;
        try {
            first.lockInterruptibly();
            firstAcquired = true;
            firstLocksHeld.countDown();
            attemptSecondLock.await();
            if (second.tryLock(600, TimeUnit.MILLISECONDS)) {
                try {
                    // This branch should not occur while both workers hold their first lock.
                } finally {
                    second.unlock();
                }
                workersCompleted.set(false);
            } else {
                timedOutOnSecondLock.incrementAndGet();
            }
            // Keep the first lock until BOTH second-lock attempts have timed out.
            bothSecondAttemptsFinished.countDown();
            if (!bothSecondAttemptsFinished.await(1, TimeUnit.SECONDS)) {
                workersCompleted.set(false);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            workersCompleted.set(false);
        } finally {
            if (firstAcquired) first.unlock();
        }
    }

    /** Both workers use the application's normal order: queue operation lock, then event-log lock. */
    private boolean runConsistentOrderTest() {
        AtomicBoolean completed = new AtomicBoolean(true);
        Runnable task = () -> {
            boolean aHeld = false;
            boolean bHeld = false;
            try {
                if (!lockA.tryLock(1, TimeUnit.SECONDS)) {
                    completed.set(false);
                    return;
                }
                aHeld = true;
                Thread.sleep(30L);
                if (!lockB.tryLock(1, TimeUnit.SECONDS)) {
                    completed.set(false);
                    return;
                }
                bHeld = true;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                completed.set(false);
            } finally {
                if (bHeld) lockB.unlock();
                if (aHeld) lockA.unlock();
            }
        };

        Thread t1 = new Thread(task, "Ordered-Liveness-T1");
        Thread t2 = new Thread(task, "Ordered-Liveness-T2");
        t1.start();
        t2.start();
        try {
            t1.join(1800L);
            t2.join(1800L);
            if (t1.isAlive() || t2.isAlive()) {
                completed.set(false);
                t1.interrupt();
                t2.interrupt();
                t1.join(500L);
                t2.join(500L);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            completed.set(false);
            t1.interrupt();
            t2.interrupt();
        }
        return completed.get() && !t1.isAlive() && !t2.isAlive();
    }
}
