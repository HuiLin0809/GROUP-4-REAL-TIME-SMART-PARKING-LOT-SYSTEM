import java.util.function.Consumer;

// One sensor thread is created for each parking space.
public class ParkingSensor implements Runnable {
    private final int sensorId;
    private final int spaceId;
    private final ParkingLot parkingLot;
    private final Consumer<String> messageOutput;
    public ParkingSensor(int sensorId, int spaceId, ParkingLot parkingLot, Consumer<String> output) {
        this.sensorId = sensorId; this.spaceId = spaceId; this.parkingLot = parkingLot; this.messageOutput = output;
    }
    @Override public void run() {
        boolean wasOccupied = false;
        try {
            while (!Thread.currentThread().isInterrupted()) {
                ParkingStatus status = parkingLot.getSpaces().get(spaceId - 1).getStatus();
                if (status == ParkingStatus.RESERVED) {
                    parkingLot.updateSensorStatus(spaceId, ParkingStatus.OCCUPIED);
                    messageOutput.accept("Sensor " + sensorId + " detected a vehicle in Space " + spaceId + ".");
                    wasOccupied = true;
                } else if (status == ParkingStatus.AVAILABLE) {
                    wasOccupied = false;
                }
                Thread.sleep(250);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
