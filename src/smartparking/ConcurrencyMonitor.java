package smartparking;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

public class ConcurrencyMonitor {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private final ReentrantLock eventLogLock = new ReentrantLock(true);
    private final ReentrantLock operationLock = new ReentrantLock(true);
    private final Deque<String> eventLog = new ArrayDeque<>();
    private final int maxEvents = 140;

    private volatile String activeLockHolder = "NONE";
    private volatile String currentLockPurpose = "Idle";
    private volatile int lockAcquisitions = 0;
    private volatile int syncCriticalEntries = 0;
    private volatile int deadlockCheckCount = 0;
    private volatile String lastLivenessStatus = "HEALTHY (No Deadlock)";
    private volatile String lastParallelStreamSummary = "Pending initial analytics...";

    public ReentrantLock getEventLogLock() { return eventLogLock; }
    public ReentrantLock getOperationLock() { return operationLock; }

    public void recordEvent(String tag, String msg) {
        String line = String.format("[%s] [%s] %s", LocalTime.now().format(FMT), tag, msg);
        eventLogLock.lock();
        try {
            eventLog.addFirst(line);
            while (eventLog.size() > maxEvents) {
                eventLog.removeLast();
            }
        } finally {
            eventLogLock.unlock();
        }
    }

    public void recordSynchronizedCriticalEntry(String threadName, String purpose) {
        syncCriticalEntries++;
        recordEvent("SYNC-LOCK", threadName + " entered synchronized ParkingLot section: " + purpose);
    }

    public void setLockInfo(String holder, String purpose) {
        this.activeLockHolder = holder;
        this.currentLockPurpose = purpose;
        if (!"NONE".equals(holder)) {
            lockAcquisitions++;
        }
    }

    /** Records whether the liveness demonstration completed successfully.
     * A failed/unfinished test must never be reported as SAFE.
     */
    public synchronized void recordLivenessOutcome(boolean testPassed,
                                                   boolean circularWaitDetected,
                                                   String details) {
        deadlockCheckCount++;
        if (!testPassed) {
            lastLivenessStatus = "FAILED: " + details;
        } else if (circularWaitDetected) {
            lastLivenessStatus = "DEADLOCK RISK PREVENTED: " + details;
        } else {
            lastLivenessStatus = "SAFE: " + details;
        }
        recordEvent("LIVENESS", lastLivenessStatus);
    }

    public void recordParallelStreamReport(String report) {
        this.lastParallelStreamSummary = report;
        recordEvent("PARALLEL-STREAM", report);
    }

    public List<String> getRecentEvents(int max) {
        eventLogLock.lock();
        try {
            List<String> list = new ArrayList<>();
            int idx = 0;
            for (String item : eventLog) {
                list.add(item);
                idx++;
                if (idx >= max) break;
            }
            return list;
        } finally {
            eventLogLock.unlock();
        }
    }

    public String getActiveLockHolder() { return activeLockHolder; }
    public String getCurrentLockPurpose() { return currentLockPurpose; }
    public int getLockAcquisitions() { return lockAcquisitions; }
    public int getSyncCriticalEntries() { return syncCriticalEntries; }
    public int getDeadlockCheckCount() { return deadlockCheckCount; }
    public String getLastLivenessStatus() { return lastLivenessStatus; }
    public String getLastParallelStreamSummary() { return lastParallelStreamSummary; }

    public void resetMonitor() {
        eventLogLock.lock();
        try {
            eventLog.clear();
        } finally {
            eventLogLock.unlock();
        }
        activeLockHolder = "NONE";
        currentLockPurpose = "Idle";
        lockAcquisitions = 0;
        syncCriticalEntries = 0;
        deadlockCheckCount = 0;
        lastLivenessStatus = "HEALTHY (No Deadlock)";
        lastParallelStreamSummary = "Pending initial analytics...";
        recordEvent("SYSTEM", "Concurrency monitor reset.");
    }
}
