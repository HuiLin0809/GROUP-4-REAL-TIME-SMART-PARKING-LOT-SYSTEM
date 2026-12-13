package smartparking;

import java.util.concurrent.ThreadLocalRandom;

public class ArrivalGeneratorTask implements Runnable {
    private final ParkingLot parkingLot;
    private volatile boolean running = true;
    private volatile boolean burstFlag = false;

    public ArrivalGeneratorTask(ParkingLot parkingLot) {
        this.parkingLot = parkingLot;
    }

    public void triggerBurst() {
        this.burstFlag = true;
    }

    public void stopGenerator() {
        this.running = false;
    }

    @Override
    public void run() {
        Thread curr = Thread.currentThread();
        while (running && !curr.isInterrupted()) {
            try {
                long base = parkingLot.getArrivalIntervalMs();
                long minWait = Math.max(400L, (long) (base * 0.7));
                long maxWait = (long) (base * 1.35) + 200L;
                long waitMs = ThreadLocalRandom.current().nextLong(minWait, maxWait);
                Thread.sleep(waitMs);
                if (!running) break;

                boolean burst = burstFlag || ThreadLocalRandom.current().nextInt(100) < 40;
                burstFlag = false;
                int count = burst ? ThreadLocalRandom.current().nextInt(2, 5) : 1;

                if (burst) {
                    parkingLot.getMonitor().recordEvent("BURST", count + " vehicles arriving simultaneously!");
                }

                for (int i = 0; i < count; i++) {
                    long stay = ThreadLocalRandom.current().nextLong(parkingLot.getMinStayMs(), parkingLot.getMaxStayMs() + 1);
                    int prio = burst ? ThreadLocalRandom.current().nextInt(Thread.NORM_PRIORITY + 1, Thread.MAX_PRIORITY + 1) : Thread.NORM_PRIORITY;
                    curr.setPriority(prio);
                    parkingLot.enqueueArrival(new Vehicle(prio, stay));
                    if (count > 1 && i < count - 1) {
                        Thread.sleep(150L);
                    }
                }
                curr.setPriority(Thread.NORM_PRIORITY);
            } catch (InterruptedException e) {
                curr.interrupt();
                break;
            }
        }
    }
}