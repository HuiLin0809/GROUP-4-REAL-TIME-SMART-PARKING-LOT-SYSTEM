import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class ParkingLot {
    private final List<ParkingSpace> spaces = new ArrayList<>();
    private final Lock entryLock = new ReentrantLock();

    public ParkingLot(int capacity) {
        for (int i = 1; i <= capacity; i++) spaces.add(new ParkingSpace(i));
    }

    // Lock protects the complete check-and-reserve operation from simultaneous entry requests.
    public int reserveAvailableSpace(Vehicle vehicle) {
        entryLock.lock();
        try {
            for (ParkingSpace space : spaces) {
                if (space.getStatus() == ParkingStatus.AVAILABLE) {
                    space.setVehicleId(vehicle.getVehicleId());
                    space.setStatus(ParkingStatus.RESERVED);
                    return space.getSpaceId();
                }
            }
            return -1;
        } finally { entryLock.unlock(); }
    }

    // synchronized protects shared parking data while sensors update the status.
    public synchronized void updateSensorStatus(int spaceId, ParkingStatus status) {
        ParkingSpace space = findSpace(spaceId);
        if (space != null) {
            space.setStatus(status);
            if (status == ParkingStatus.AVAILABLE) space.setVehicleId("");
        }
    }

    public synchronized boolean releaseVehicle(String vehicleId) {
        return releaseVehicleAndGetSpace(vehicleId) != -1;
    }

    public synchronized int releaseVehicleAndGetSpace(String vehicleId) {
        for (ParkingSpace space : spaces) {
            if (space.getVehicleId().equalsIgnoreCase(vehicleId)
                    && space.getStatus() != ParkingStatus.AVAILABLE) {
                int id = space.getSpaceId();
                space.setStatus(ParkingStatus.AVAILABLE);
                space.setVehicleId("");
                return id;
            }
        }
        return -1;
    }

    private ParkingSpace findSpace(int id) {
        for (ParkingSpace space : spaces) if (space.getSpaceId() == id) return space;
        return null;
    }
    public synchronized List<ParkingSpace> getSpaces() {
        return Collections.unmodifiableList(new ArrayList<>(spaces));
    }
    public synchronized int getAvailableCount() {
        return (int) spaces.stream().filter(s -> s.getStatus() == ParkingStatus.AVAILABLE).count();
    }
    public synchronized int getOccupiedCount() {
        return (int) spaces.stream().filter(s -> s.getStatus() == ParkingStatus.OCCUPIED).count();
    }
    public synchronized int getReservedCount() {
        return (int) spaces.stream().filter(s -> s.getStatus() == ParkingStatus.RESERVED).count();
    }
    public int getTotalCount() { return spaces.size(); }
}
