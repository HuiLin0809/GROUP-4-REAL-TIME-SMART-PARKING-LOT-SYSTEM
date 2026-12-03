import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

// Entry gate worker: allocates a space and schedules an automatic vehicle departure.
public class EntryGateController implements Runnable {
    private final String gateName;
    private final ParkingLot parkingLot;
    private final BlockingQueue<Vehicle> entryQueue;
    private final BlockingQueue<String> exitQueue;
    private final ParkingManager parkingManager;
    private final ScheduledExecutorService departureScheduler;
    private final Consumer<String> output;

    public EntryGateController(String gateName, ParkingLot lot, BlockingQueue<Vehicle> entryQueue,
            BlockingQueue<String> exitQueue, ParkingManager manager,
            ScheduledExecutorService scheduler, Consumer<String> output) {
        this.gateName = gateName; this.parkingLot = lot; this.entryQueue = entryQueue;
        this.exitQueue = exitQueue; this.parkingManager = manager;
        this.departureScheduler = scheduler; this.output = output;
    }
    public void processVehicle(Vehicle vehicle) {
        int spaceId = parkingLot.reserveAvailableSpace(vehicle);
        if (spaceId == -1) {
            output.accept(gateName + ": ENTRY REJECTED - " + vehicle.getVehicleId() + " (parking lot full).");
        } else {
            parkingManager.addRecord(new ParkingRecord(vehicle.getVehicleId(), "ENTERED", spaceId));
            output.accept(gateName + ": " + vehicle.getVehicleId() + " assigned to Space " + spaceId + ".");
            long delay = ThreadLocalRandom.current().nextLong(20000, 28000);
            departureScheduler.schedule(() -> exitQueue.offer(vehicle.getVehicleId()), delay, TimeUnit.MILLISECONDS);
        }
    }
    @Override public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) processVehicle(entryQueue.take());
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
