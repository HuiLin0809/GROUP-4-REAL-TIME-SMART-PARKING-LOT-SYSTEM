package smartparking;

public class SensorMonitorTask implements Runnable {
    private final int slotId;
    private final ParkingLot parkingLot;
    private volatile boolean running = true;

    public SensorMonitorTask(int slotId, ParkingLot parkingLot) {
        this.slotId = slotId;
        this.parkingLot = parkingLot;
    }

    public void stopSensor() { running = false; }

    @Override
    public void run() {
        String name = Thread.currentThread().getName();
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                Thread.sleep(parkingLot.getSensorPollIntervalMs());
                if (!running) break;

                ParkingSlot slot = parkingLot.getSlots().get(slotId - 1);
                long now = System.currentTimeMillis();
                SlotStatus st = slot.getStatus();

                if (st == SlotStatus.OCCUPIED && slot.getParkedUntilMillis() > 0 && now >= slot.getParkedUntilMillis()) {
                    parkingLot.startExiting(slotId, name);
                } else if (st == SlotStatus.EXITING && slot.getExitCompleteMillis() > 0 && now >= slot.getExitCompleteMillis()) {
                    parkingLot.finishExitAndAdmitWaiting(slotId, name);
                }

                if (slotId % 10 == 0) {
                    Thread.yield();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}
