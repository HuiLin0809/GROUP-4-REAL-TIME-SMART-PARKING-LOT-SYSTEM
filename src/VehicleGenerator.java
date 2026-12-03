import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

// Producer thread: generates simulated vehicles automatically.
public class VehicleGenerator implements Runnable {
    private final BlockingQueue<Vehicle> vehicleQueue;
    private int vehicleCount = 1;
    public VehicleGenerator(BlockingQueue<Vehicle> queue) { this.vehicleQueue = queue; }
    @Override public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Vehicle vehicle = new Vehicle("CAR" + String.format("%03d", vehicleCount++));
                vehicleQueue.put(vehicle);
                TimeUnit.MILLISECONDS.sleep(500);
            }
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
