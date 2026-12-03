import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ParkingRecord {
    private final String vehicleId;
    private final String action;
    private final int spaceId;
    private final LocalDateTime time;

    public ParkingRecord(String vehicleId, String action, int spaceId) {
        this.vehicleId = vehicleId; this.action = action; this.spaceId = spaceId;
        this.time = LocalDateTime.now();
    }
    public String getVehicleId() { return vehicleId; }
    public String getAction() { return action; }
    public int getSpaceId() { return spaceId; }
    @Override public String toString() {
        return time.format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "  " + vehicleId + "  " + action + "  Space " + spaceId;
    }
}
