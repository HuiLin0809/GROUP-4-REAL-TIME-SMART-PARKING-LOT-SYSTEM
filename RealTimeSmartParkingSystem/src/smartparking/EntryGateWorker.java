package smartparking;

public class EntryGateWorker implements Runnable {
    private final ParkingLot parkingLot;
    private volatile boolean running = true;

    public EntryGateWorker(ParkingLot parkingLot) {
        this.parkingLot = parkingLot;
    }

    public void stopWorker() { running = false; }

    @Override
    public void run() {
        String name = Thread.currentThread().getName();
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                Vehicle v = parkingLot.pollNextArrival();
                if (v == null) {
                    Thread.sleep(200L);
                    continue;
                }
                // processVehicleEntry is synchronized; its intrinsic monitor protects slot allocation.
                parkingLot.processVehicleEntry(v, name);
                Thread.sleep(220L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}
