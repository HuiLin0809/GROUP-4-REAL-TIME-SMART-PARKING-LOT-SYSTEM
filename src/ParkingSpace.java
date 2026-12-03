public class ParkingSpace {
    private final int spaceId;
    private ParkingStatus status = ParkingStatus.AVAILABLE;
    private String vehicleId = "";

    public ParkingSpace(int spaceId) { this.spaceId = spaceId; }
    public int getSpaceId() { return spaceId; }
    public synchronized ParkingStatus getStatus() { return status; }
    public synchronized String getVehicleId() { return vehicleId; }
    public synchronized void setStatus(ParkingStatus status) { this.status = status; }
    public synchronized void setVehicleId(String vehicleId) { this.vehicleId = vehicleId; }
}
