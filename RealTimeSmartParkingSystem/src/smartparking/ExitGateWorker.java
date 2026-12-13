package smartparking;

public class ExitGateWorker implements Runnable {
    private final ParkingLot parkingLot;
    private volatile boolean running = true;

    public ExitGateWorker(ParkingLot parkingLot) {
        this.parkingLot = parkingLot;
    }

    public void stopWorker() { running = false; }

    @Override
    public void run() {
        String name = Thread.currentThread().getName();
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                Thread.sleep(450L);
                if (!running) break;
                long now = System.currentTimeMillis();
                for (ParkingSlot slot : parkingLot.getSlots()) {
                    if (slot.getStatus() == SlotStatus.EXITING
                            && slot.getExitCompleteMillis() > 0
                            && now >= slot.getExitCompleteMillis()) {
                        parkingLot.finishExitAndAdmitWaiting(slot.getSlotId(), name);
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}
