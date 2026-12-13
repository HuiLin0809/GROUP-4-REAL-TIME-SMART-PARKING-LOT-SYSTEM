package smartparking;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class ParkingLot {
    public static final int TOTAL_SPACES = 30;
    public static final int MAX_WAITING_QUEUE = 10;

    private final List<ParkingSlot> slots;
    private final Deque<Vehicle> entryQueue = new ArrayDeque<>();
    private final Deque<Vehicle> waitingQueue = new ArrayDeque<>();
    private final List<Vehicle> recentExited = new ArrayList<>();
    private final List<Vehicle> recentRejected = new ArrayList<>();
    private final ConcurrencyMonitor monitor;

    private volatile boolean gateOpen = true;
    private volatile boolean exitGateActive = true;
    private volatile int totalAdmitted = 0;
    private volatile int totalExited = 0;
    private volatile int totalRejected = 0;

    // Default tuned so the 30 spaces fill up smoothly (~20-25s),
    // stay occupied long enough (35-50s) to show FULL lot + WAITING + REJECTED,
    // and then clearly transition EXITING (2.5s) -> AVAILABLE!
    private volatile long arrivalIntervalMs = 1500L;
    private volatile long sensorPollIntervalMs = 250L;
    private volatile long minStayMs = 35000L;
    private volatile long maxStayMs = 50000L;
    private volatile long reserveConfirmMs = 1100L;
    private volatile long exitProcessDelayMs = 2500L;

    public ParkingLot(ConcurrencyMonitor monitor) {
        this.monitor = monitor;
        List<ParkingSlot> temp = new ArrayList<>(TOTAL_SPACES);
        for (int i = 1; i <= TOTAL_SPACES; i++) {
            temp.add(new ParkingSlot(i));
        }
        this.slots = Collections.unmodifiableList(temp);
    }

    public List<ParkingSlot> getSlots() { return slots; }
    public ConcurrencyMonitor getMonitor() { return monitor; }
    public boolean isGateOpen() { return gateOpen; }
    public boolean isExitGateActive() { return exitGateActive; }
    public int getTotalAdmitted() { return totalAdmitted; }
    public int getTotalExited() { return totalExited; }
    public int getTotalRejected() { return totalRejected; }

    public long getArrivalIntervalMs() { return arrivalIntervalMs; }
    public long getSensorPollIntervalMs() { return sensorPollIntervalMs; }
    public long getMinStayMs() { return minStayMs; }
    public long getMaxStayMs() { return maxStayMs; }
    public long getReserveConfirmMs() { return reserveConfirmMs; }
    public long getExitProcessDelayMs() { return exitProcessDelayMs; }

    public void setTimingProfile(long arrivalMs, long minStay, long maxStay, long exitDelay) {
        this.arrivalIntervalMs = Math.max(400L, arrivalMs);
        this.minStayMs = Math.max(2000L, minStay);
        this.maxStayMs = Math.max(this.minStayMs + 1000L, maxStay);
        this.exitProcessDelayMs = Math.max(300L, exitDelay);
        monitor.recordEvent("CONFIG", String.format("Timing updated -> Arrival=~%.1fs, Stay=%d-%ds, ExitDelay=%.1fs",
                this.arrivalIntervalMs / 1000.0, this.minStayMs / 1000, this.maxStayMs / 1000, this.exitProcessDelayMs / 1000.0));
    }

    public void setStayRangeMs(long minMs, long maxMs) {
        this.minStayMs = Math.max(2000L, minMs);
        this.maxStayMs = Math.max(this.minStayMs + 1000L, maxMs);
    }

    public void setExitProcessDelayMs(long delayMs) {
        this.exitProcessDelayMs = Math.max(300L, delayMs);
    }

    public void enqueueArrival(Vehicle vehicle) {
        ReentrantLock lock = monitor.getOperationLock();
        String tName = Thread.currentThread().getName();
        try {
            if (lock.tryLock(800L, TimeUnit.MILLISECONDS)) {
                try {
                    monitor.setLockInfo(tName + " [ReentrantLock]", "Enqueue " + vehicle.getPlateNumber());
                    entryQueue.addLast(vehicle);
                    monitor.recordEvent("ARRIVAL", vehicle.getPlateNumber() + " arrived at entry queue (queue=" + entryQueue.size() + ")");
                } finally {
                    monitor.setLockInfo("NONE", "Idle");
                    lock.unlock();
                }
            } else {
                rejectVehicle(vehicle, "Entry queue lock timeout");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            rejectVehicle(vehicle, "Arrival interrupted before enqueue");
        }
    }

    private synchronized void rejectVehicle(Vehicle vehicle, String reason) {
        vehicle.setQueueStatus("REJECTED");
        totalRejected++;
        recentRejected.add(0, vehicle);
        if (recentRejected.size() > 20) recentRejected.remove(recentRejected.size() - 1);
        monitor.recordEvent("REJECTED", vehicle.getPlateNumber() + " rejected: " + reason);
    }

    public Vehicle pollNextArrival() throws InterruptedException {
        ReentrantLock lock = monitor.getOperationLock();
        String tName = Thread.currentThread().getName();
        lock.lockInterruptibly();
        try {
            monitor.setLockInfo(tName + " [ReentrantLock]", "Dequeue arrival");
            return entryQueue.pollFirst();
        } finally {
            monitor.setLockInfo("NONE", "Idle");
            lock.unlock();
        }
    }

    public synchronized String processVehicleEntry(Vehicle vehicle, String workerName) {
        monitor.recordSynchronizedCriticalEntry(workerName, "processVehicleEntry / slot allocation");
        for (ParkingSlot slot : slots) {
            if (slot.getStatus() == SlotStatus.AVAILABLE) {
                slot.occupy(vehicle);
                totalAdmitted++;
                refreshGateFlagLocked();
                long staySec = vehicle.getStayDurationMs() / 1000L;
                monitor.recordEvent("OCCUPIED", workerName + " parked " + vehicle.getPlateNumber()
                        + " into " + slot.getSlotCode() + " (" + staySec + "s stay, Avail=" + countLocked(SlotStatus.AVAILABLE) + ")");
                return "OCCUPIED:" + slot.getSlotCode();
            }
        }

        gateOpen = false;
        if (waitingQueue.size() < MAX_WAITING_QUEUE) {
            vehicle.setQueueStatus("WAITING");
            waitingQueue.addLast(vehicle);
            monitor.recordEvent("GATE-CLOSED", "Lot FULL (30/30)! Gate CLOSED. " + vehicle.getPlateNumber()
                    + " waiting (" + waitingQueue.size() + "/" + MAX_WAITING_QUEUE + ")");
            return "WAITING";
        } else {
            vehicle.setQueueStatus("REJECTED");
            totalRejected++;
            recentRejected.add(0, vehicle);
            if (recentRejected.size() > 20) recentRejected.remove(recentRejected.size() - 1);
            monitor.recordEvent("REJECTED", "Lot FULL & Waiting Queue FULL (10/10)! " + vehicle.getPlateNumber() + " REJECTED.");
            return "REJECTED";
        }
    }

    public synchronized void startExiting(int slotId, String sensorName) {
        ParkingSlot slot = slots.get(slotId - 1);
        if (slot.getStatus() == SlotStatus.OCCUPIED) {
            slot.beginExiting(exitProcessDelayMs);
            String plate = slot.getCurrentVehicle() != null ? slot.getCurrentVehicle().getPlateNumber() : "CAR";
            monitor.recordEvent("EXITING", sensorName + " detected departure of " + plate + " from " + slot.getSlotCode());
        }
    }

    public synchronized Vehicle finishExitAndAdmitWaiting(int slotId, String actorName) {
        ParkingSlot slot = slots.get(slotId - 1);
        if (slot.getStatus() != SlotStatus.EXITING) return null;

        Vehicle departed = slot.releaseToAvailable();
        totalExited++;
        if (departed != null) {
            recentExited.add(0, departed);
            if (recentExited.size() > 20) recentExited.remove(recentExited.size() - 1);
        }
        refreshGateFlagLocked();
        monitor.recordEvent("AVAILABLE", actorName + " cleared " + slot.getSlotCode()
                + (departed != null ? " (" + departed.getPlateNumber() + " exited)" : "")
                + " -> Avail=" + countLocked(SlotStatus.AVAILABLE));

        Vehicle nextWaiting = waitingQueue.pollFirst();
        if (nextWaiting != null) {
            slot.occupy(nextWaiting);
            totalAdmitted++;
            refreshGateFlagLocked();
            monitor.recordEvent("ADMIT-WAITING", "Waiting " + nextWaiting.getPlateNumber()
                    + " entered freed " + slot.getSlotCode() + " -> OCCUPIED (Remaining waiting=" + waitingQueue.size() + ")");
            return nextWaiting;
        }
        return null;
    }

    private void refreshGateFlagLocked() {
        gateOpen = countLocked(SlotStatus.AVAILABLE) > 0;
    }

    private int countLocked(SlotStatus st) {
        int c = 0;
        for (ParkingSlot s : slots) {
            if (s.getStatus() == st) c++;
        }
        return c;
    }

    public synchronized int getAvailableCount() { return countLocked(SlotStatus.AVAILABLE); }
    public synchronized int getOccupiedCount() { return countLocked(SlotStatus.OCCUPIED); }
    public synchronized int getExitingCount() { return countLocked(SlotStatus.EXITING); }
    public int getEntryQueueSize() {
        ReentrantLock lock = monitor.getOperationLock();
        lock.lock();
        try { return entryQueue.size(); }
        finally { lock.unlock(); }
    }

    public synchronized int getWaitingQueueSize() { return waitingQueue.size(); }

    public List<Vehicle> getEntryQueueSnapshot() {
        ReentrantLock lock = monitor.getOperationLock();
        lock.lock();
        try { return new ArrayList<>(entryQueue); }
        finally { lock.unlock(); }
    }

    /** Returns a consistent snapshot of the vehicles currently assigned to parking slots. */
    public synchronized List<Vehicle> getAllocatedVehicleSnapshot() {
        List<Vehicle> allocated = new ArrayList<>();
        for (ParkingSlot slot : slots) {
            Vehicle vehicle = slot.getCurrentVehicle();
            if (vehicle != null) allocated.add(vehicle);
        }
        return allocated;
    }

    public synchronized List<Vehicle> getWaitingQueueSnapshot() { return new ArrayList<>(waitingQueue); }
    public synchronized List<Vehicle> getRecentExitedSnapshot() { return new ArrayList<>(recentExited); }
    public synchronized List<Vehicle> getRecentRejectedSnapshot() { return new ArrayList<>(recentRejected); }

    public String runParallelStreamAnalytics() {
        final List<SlotStatus> statusSnapshot;
        final List<Integer> occupancySnapshot;
        synchronized (this) {
            statusSnapshot = slots.stream().map(ParkingSlot::getStatus).collect(Collectors.toList());
            occupancySnapshot = slots.stream().map(ParkingSlot::getTotalOccupancyCount).collect(Collectors.toList());
        }
        Map<SlotStatus, Long> counts = statusSnapshot.parallelStream()
                .collect(Collectors.groupingBy(st -> st, Collectors.counting()));

        int totalTurns = occupancySnapshot.parallelStream().reduce(0, Integer::sum);

        IntSummaryStatistics stats = occupancySnapshot.parallelStream()
                .mapToInt(Integer::intValue).summaryStatistics();

        final int n = 80_000;
        int[] data = IntStream.range(0, n).map(i -> ((i * 31) % 100) + 1).toArray();

        long tSeqStart = System.nanoTime();
        long seqSum = 0;
        for (int v : data) seqSum += (v * 2L);
        long seqNs = System.nanoTime() - tSeqStart;

        long tParStart = System.nanoTime();
        int parts = 4;
        int chunk = n / parts;
        long parSum = IntStream.range(0, parts)
                .parallel()
                .mapToLong(p -> {
                    int start = p * chunk;
                    int end = (p == parts - 1) ? n : start + chunk;
                    long partial = 0;
                    for (int i = start; i < end; i++) partial += (data[i] * 2L);
                    return partial;
                })
                .reduce(0L, Long::sum);
        long parNs = System.nanoTime() - tParStart;

        String summary = String.format(
                "A:%d O:%d E:%d | Turns:%d (avg %.1f) | Seq=%.2fms vs Par=%.2fms (Sum=%d)",
                counts.getOrDefault(SlotStatus.AVAILABLE, 0L),
                counts.getOrDefault(SlotStatus.OCCUPIED, 0L),
                counts.getOrDefault(SlotStatus.EXITING, 0L),
                totalTurns, stats.getAverage(), seqNs / 1_000_000.0, parNs / 1_000_000.0, parSum
        );
        monitor.recordParallelStreamReport(summary);
        return summary;
    }

    public synchronized void resetLot() {
        ReentrantLock queueLock = monitor.getOperationLock();
        queueLock.lock();
        try { entryQueue.clear(); }
        finally { queueLock.unlock(); }
        waitingQueue.clear();
        recentExited.clear();
        recentRejected.clear();
        totalAdmitted = 0;
        totalExited = 0;
        totalRejected = 0;
        gateOpen = true;
        exitGateActive = true;
        Vehicle.resetCounter();
        for (ParkingSlot s : slots) s.resetSlot();
        monitor.recordEvent("SYSTEM", "Lot reset to 30 AVAILABLE spaces.");
    }
}
