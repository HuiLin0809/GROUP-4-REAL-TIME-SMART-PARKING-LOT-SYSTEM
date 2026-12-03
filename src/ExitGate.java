import java.util.concurrent.BlockingQueue;
import java.util.function.Consumer;

// Exit gate worker: releases a space when a simulated vehicle leaves.
public class ExitGate implements Runnable {
    private final String gateName;
    private final BlockingQueue<String> exitQueue;
    private final ParkingLot parkingLot;
    private final ParkingManager parkingManager;
    private final Consumer<String> output;

    public ExitGate(String gateName, BlockingQueue<String> exitQueue, ParkingLot lot,
                    ParkingManager manager, Consumer<String> output) {
        this.gateName = gateName; this.exitQueue = exitQueue; this.parkingLot = lot;
        this.parkingManager = manager; this.output = output;
    }
    @Override public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                String vehicleId = exitQueue.take();
                int spaceId = parkingLot.releaseVehicleAndGetSpace(vehicleId);
                if (spaceId != -1) {
                    parkingManager.addRecord(new ParkingRecord(vehicleId, "EXITED", spaceId));
                    output.accept(gateName + ": " + vehicleId + " exited. Space " + spaceId + " is AVAILABLE.");
                }
            }
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
