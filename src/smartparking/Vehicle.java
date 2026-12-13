package smartparking;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

public class Vehicle {
    private static final AtomicInteger COUNTER = new AtomicInteger(1);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final String plateNumber;
    private final int priorityLevel;
    private final String arrivalTimeStr;
    private final long stayDurationMs;
    private volatile String queueStatus;
    private volatile int assignedSlotId = -1;

    public Vehicle(int priorityLevel, long stayDurationMs) {
        this.plateNumber = String.format("CAR-%03d", COUNTER.getAndIncrement());
        this.priorityLevel = Math.max(Thread.MIN_PRIORITY, Math.min(Thread.MAX_PRIORITY, priorityLevel));
        this.arrivalTimeStr = LocalTime.now().format(FMT);
        this.stayDurationMs = stayDurationMs;
        this.queueStatus = "WAITING";
    }

    public static void resetCounter() {
        COUNTER.set(1);
    }

    public String getPlateNumber() { return plateNumber; }
    public int getPriorityLevel() { return priorityLevel; }
    public String getArrivalTimeStr() { return arrivalTimeStr; }
    public long getStayDurationMs() { return stayDurationMs; }
    public String getQueueStatus() { return queueStatus; }
    public void setQueueStatus(String queueStatus) { this.queueStatus = queueStatus; }
    public int getAssignedSlotId() { return assignedSlotId; }
    public void setAssignedSlotId(int assignedSlotId) { this.assignedSlotId = assignedSlotId; }

    @Override
    public String toString() {
        String slotStr = assignedSlotId > 0 ? String.format(" [P%02d]", assignedSlotId) : "";
        return plateNumber + slotStr + " (" + queueStatus + ")";
    }
}
