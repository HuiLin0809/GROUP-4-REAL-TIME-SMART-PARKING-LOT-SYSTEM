package smartparking;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/** Repeatable checks for shared-state safety, queue coordination, liveness and shutdown. */
public class ConcurrencyTestSuite {
    private static int passedChecks = 0;

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAIL: " + message);
        passedChecks++;
        System.out.println("PASS: " + message);
    }

    private static void joinAndCheck(Thread thread, long timeoutMs, String description)
            throws InterruptedException {
        thread.join(timeoutMs);
        if (thread.isAlive()) {
            thread.interrupt();
            thread.join(500L);
        }
        check(!thread.isAlive(), description + " terminates within timeout");
    }

    private static void testConcurrentParkingAllocation() throws Exception {
        System.out.println("\n=== TEST 1: Concurrent synchronized parking allocation ===");
        ConcurrencyMonitor monitor = new ConcurrencyMonitor();
        ParkingLot lot = new ParkingLot(monitor);
        CountDownLatch ready = new CountDownLatch(45);
        CountDownLatch start = new CountDownLatch(1);
        Thread[] workers = new Thread[45];

        for (int i = 0; i < workers.length; i++) {
            workers[i] = new Thread(() -> {
                ready.countDown();
                try {
                    start.await();
                    Vehicle vehicle = new Vehicle(Thread.NORM_PRIORITY, 1200L);
                    lot.processVehicleEntry(vehicle, Thread.currentThread().getName());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, "Allocation-Worker-" + i);
            workers[i].start();
        }

        check(ready.await(3, java.util.concurrent.TimeUnit.SECONDS),
                "All 45 workers reach the start barrier before competing for shared slots");
        start.countDown();
        for (Thread worker : workers) joinAndCheck(worker, 5000L, worker.getName());

        int active = lot.getOccupiedCount() + lot.getExitingCount();
        check(active <= ParkingLot.TOTAL_SPACES, "Shared parking capacity never exceeds 30 spaces");
        check(lot.getOccupiedCount() == 30, "Exactly 30 parking slots are occupied");
        check(lot.getWaitingQueueSize() == ParkingLot.MAX_WAITING_QUEUE,
                "Waiting queue stops at its maximum capacity of 10");
        check(lot.getTotalRejected() == 5, "Five excess vehicles are rejected and counted");
        check(monitor.getSyncCriticalEntries() == 45,
                "All 45 allocation attempts enter the synchronized critical section");

        Set<String> uniquePlates = new HashSet<>();
        for (Vehicle vehicle : lot.getAllocatedVehicleSnapshot()) uniquePlates.add(vehicle.getPlateNumber());
        check(uniquePlates.size() == 30,
                "The 30 shared slots contain 30 unique vehicles with no duplicate allocation");
    }

    private static void testConcurrentEntryQueue() throws Exception {
        System.out.println("\n=== TEST 2: Concurrent entry queue operations ===");
        ParkingLot lot = new ParkingLot(new ConcurrencyMonitor());
        int producerCount = 4;
        int vehiclesPerProducer = 25;
        Thread[] producers = new Thread[producerCount];
        for (int p = 0; p < producerCount; p++) {
            producers[p] = new Thread(() -> {
                for (int i = 0; i < vehiclesPerProducer; i++)
                    lot.enqueueArrival(new Vehicle(Thread.NORM_PRIORITY, 5000L));
            }, "Queue-Producer-" + p);
            producers[p].start();
        }
        for (Thread producer : producers) joinAndCheck(producer, 5000L, producer.getName());

        int expected = producerCount * vehiclesPerProducer;
        check(lot.getEntryQueueSize() == expected,
                "All 100 concurrently enqueued vehicles remain in the entry queue");

        AtomicInteger consumed = new AtomicInteger();
        Thread[] consumers = new Thread[3];
        for (int c = 0; c < consumers.length; c++) {
            consumers[c] = new Thread(() -> {
                try {
                    Vehicle next;
                    while ((next = lot.pollNextArrival()) != null) consumed.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, "Queue-Consumer-" + c);
            consumers[c].start();
        }
        for (Thread consumer : consumers) joinAndCheck(consumer, 5000L, consumer.getName());
        check(consumed.get() == expected, "Concurrent consumers retrieve every queued vehicle exactly once");
        check(lot.getEntryQueueSize() == 0, "Entry queue is empty after all consumers finish");
    }

    private static void testQueueLockTimeoutRejection() throws Exception {
        System.out.println("\n=== TEST 3: Entry queue lock-timeout handling ===");
        ConcurrencyMonitor monitor = new ConcurrencyMonitor();
        ParkingLot lot = new ParkingLot(monitor);
        ReentrantLock queueLock = monitor.getOperationLock();
        Vehicle blockedVehicle = new Vehicle(Thread.NORM_PRIORITY, 5000L);
        queueLock.lock();
        Thread producer = new Thread(() -> lot.enqueueArrival(blockedVehicle), "Blocked-Queue-Producer");
        try {
            producer.start();
            joinAndCheck(producer, 2000L, "Queue producer exits after lock timeout");
        } finally {
            queueLock.unlock();
        }
        check("REJECTED".equals(blockedVehicle.getQueueStatus()),
                "Vehicle is explicitly marked REJECTED when queue lock acquisition times out");
        check(lot.getTotalRejected() == 1, "Lock-timeout rejection increments rejected counter");
        check(lot.getEntryQueueSize() == 0, "Timed-out vehicle is not silently inserted into the queue");
    }

    private static void testLiveness() {
        System.out.println("\n=== TEST 4: Liveness and deadlock prevention demonstration ===");
        ConcurrencyMonitor monitor = new ConcurrencyMonitor();
        String result = new LivenessController(monitor).runLockOrderingTest();
        check(result.startsWith("DEADLOCK RISK PREVENTED:"),
                "Opposite lock ordering exposes circular-wait risk and timed tryLock prevents permanent deadlock");
        check(result.contains("operationLock -> eventLogLock"),
                "Consistent application lock ordering completes after the risk demonstration");
        check(!result.startsWith("FAILED:"), "Successful liveness demonstration is not reported as failed");

        monitor.recordLivenessOutcome(false, false, "Simulated worker timeout");
        check(monitor.getLastLivenessStatus().startsWith("FAILED:"),
                "A failed liveness check is never labelled SAFE");
    }

    private static void testRepeatedStartStop() {
        System.out.println("\n=== TEST 5: Repeated simulation start/stop ===");
        SimulationEngine engine = new SimulationEngine();
        for (int cycle = 1; cycle <= 3; cycle++) {
            engine.startSimulation();
            check(engine.isRunning(), "Simulation cycle " + cycle + " starts");
            engine.stopSimulation();
            check(!engine.isRunning(), "Simulation cycle " + cycle + " stops");
            check(engine.wasLastShutdownClean(),
                    "All workers and scheduled analytics terminate in cycle " + cycle);
        }
    }

    public static void main(String[] args) throws Exception {
        testConcurrentParkingAllocation();
        testConcurrentEntryQueue();
        testQueueLockTimeoutRejection();
        testLiveness();
        testRepeatedStartStop();
        System.out.println("\nALL TESTS PASSED: " + passedChecks + " checks completed.");
    }
}
