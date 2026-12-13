package smartparking;

public class ParkingSlot {
    private final int slotId;
    private volatile SlotStatus status;
    private volatile Vehicle currentVehicle;
    private volatile long stateChangedMillis;
    private volatile long parkedUntilMillis;
    private volatile long exitCompleteMillis;
    private volatile int totalOccupancyCount;

    public ParkingSlot(int slotId) {
        this.slotId = slotId;
        this.status = SlotStatus.AVAILABLE;
        this.stateChangedMillis = System.currentTimeMillis();
    }

    public int getSlotId() { return slotId; }
    public String getSlotCode() { return String.format("P%02d", slotId); }
    public SlotStatus getStatus() { return status; }
    public Vehicle getCurrentVehicle() { return currentVehicle; }
    public long getStateChangedMillis() { return stateChangedMillis; }
    public long getParkedUntilMillis() { return parkedUntilMillis; }
    public long getExitCompleteMillis() { return exitCompleteMillis; }
    public int getTotalOccupancyCount() { return totalOccupancyCount; }

    public int getRemainingStaySeconds() {
        if (status != SlotStatus.OCCUPIED || parkedUntilMillis <= 0) return 0;
        long rem = parkedUntilMillis - System.currentTimeMillis();
        return (int) Math.max(0L, (rem + 999L) / 1000L);
    }

    public void occupy(Vehicle vehicle) {
        this.status = SlotStatus.OCCUPIED;
        this.currentVehicle = vehicle;
        this.stateChangedMillis = System.currentTimeMillis();
        long stay = (vehicle != null) ? vehicle.getStayDurationMs() : 40000L;
        this.parkedUntilMillis = this.stateChangedMillis + stay;
        this.totalOccupancyCount++;
        if (vehicle != null) {
            vehicle.setAssignedSlotId(slotId);
            vehicle.setQueueStatus("PARKED");
        }
    }

    public void beginExiting(long exitDelayMs) {
        this.status = SlotStatus.EXITING;
        this.stateChangedMillis = System.currentTimeMillis();
        this.exitCompleteMillis = this.stateChangedMillis + exitDelayMs;
        if (currentVehicle != null) {
            currentVehicle.setQueueStatus("EXITING");
        }
    }

    public Vehicle releaseToAvailable() {
        Vehicle departed = this.currentVehicle;
        if (departed != null) {
            departed.setQueueStatus("EXITED");
        }
        this.currentVehicle = null;
        this.status = SlotStatus.AVAILABLE;
        this.parkedUntilMillis = 0L;
        this.exitCompleteMillis = 0L;
        this.stateChangedMillis = System.currentTimeMillis();
        return departed;
    }

    public void resetSlot() {
        this.currentVehicle = null;
        this.status = SlotStatus.AVAILABLE;
        this.parkedUntilMillis = 0L;
        this.exitCompleteMillis = 0L;
        this.stateChangedMillis = System.currentTimeMillis();
        this.totalOccupancyCount = 0;
    }
}
