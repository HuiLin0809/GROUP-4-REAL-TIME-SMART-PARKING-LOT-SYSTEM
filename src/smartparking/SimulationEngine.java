package smartparking;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class SimulationEngine {
    private final ConcurrencyMonitor monitor = new ConcurrencyMonitor();
    private final ParkingLot parkingLot = new ParkingLot(monitor);
    private final LivenessController livenessController = new LivenessController(monitor);

    private final List<SensorMonitorTask> sensorTasks = new ArrayList<>();
    private final List<Thread> sensorThreads = new ArrayList<>();
    private final List<EntryGateWorker> entryWorkers = new ArrayList<>();
    private final List<Thread> entryThreads = new ArrayList<>();

    private ArrivalGeneratorTask arrivalTask;
    private Thread arrivalThread;
    private ExitGateWorker exitTask;
    private Thread exitThread;
    private ScheduledExecutorService streamExecutor;
    private Thread livenessInitThread;
    private volatile boolean running = false;
    private volatile boolean lastShutdownClean = true;

    public ParkingLot getParkingLot() { return parkingLot; }
    public ConcurrencyMonitor getMonitor() { return monitor; }
    public boolean isRunning() { return running; }
    public boolean wasLastShutdownClean() { return lastShutdownClean; }

    public synchronized void startSimulation() {
        if (running) return;
        running = true;
        lastShutdownClean = false;
        monitor.recordEvent("START", "Simulation started with 30 sensor threads + gate threads.");

        sensorTasks.clear();
        sensorThreads.clear();
        for (int i = 1; i <= ParkingLot.TOTAL_SPACES; i++) {
            SensorMonitorTask task = new SensorMonitorTask(i, parkingLot);
            Thread t = new Thread(task, String.format("Sensor-P%02d", i));
            t.setDaemon(true);
            sensorTasks.add(task);
            sensorThreads.add(t);
            t.start();
        }

        arrivalTask = new ArrivalGeneratorTask(parkingLot);
        arrivalThread = new Thread(arrivalTask, "ArrivalGeneratorThread");
        arrivalThread.setDaemon(true);
        arrivalThread.setPriority(Thread.NORM_PRIORITY + 1);
        arrivalThread.start();

        entryWorkers.clear();
        entryThreads.clear();
        for (int i = 1; i <= 2; i++) {
            EntryGateWorker w = new EntryGateWorker(parkingLot);
            Thread wt = new Thread(w, "EntryGateThread-" + i);
            wt.setDaemon(true);
            wt.setPriority(Thread.NORM_PRIORITY + 1);
            entryWorkers.add(w);
            entryThreads.add(wt);
            wt.start();
        }

        exitTask = new ExitGateWorker(parkingLot);
        exitThread = new Thread(exitTask, "ExitGateThread");
        exitThread.setDaemon(true);
        exitThread.start();

        streamExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread st = new Thread(r, "ParallelStreamThread");
            st.setDaemon(true);
            return st;
        });
        streamExecutor.scheduleAtFixedRate(() -> {
            if (running) parkingLot.runParallelStreamAnalytics();
        }, 2L, 5L, TimeUnit.SECONDS);

        livenessInitThread = new Thread(() -> {
            try {
                Thread.sleep(1000L);
                if (running) livenessController.runLockOrderingTest();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "InitLivenessThread");
        livenessInitThread.setDaemon(true);
        livenessInitThread.start();
    }

    public synchronized void stopSimulation() {
        if (!running) return;
        running = false;
        lastShutdownClean = true;
        monitor.recordEvent("STOP", "Stopping simulation and verifying worker termination...");

        if (arrivalTask != null) arrivalTask.stopGenerator();
        for (EntryGateWorker w : entryWorkers) w.stopWorker();
        if (exitTask != null) exitTask.stopWorker();
        for (SensorMonitorTask sensor : sensorTasks) sensor.stopSensor();

        interruptIfAlive(arrivalThread);
        for (Thread t : entryThreads) interruptIfAlive(t);
        interruptIfAlive(exitThread);
        for (Thread t : sensorThreads) interruptIfAlive(t);
        interruptIfAlive(livenessInitThread);

        lastShutdownClean &= joinAndVerify(arrivalThread, 1200L);
        for (Thread t : entryThreads) lastShutdownClean &= joinAndVerify(t, 1200L);
        lastShutdownClean &= joinAndVerify(exitThread, 1200L);
        for (Thread t : sensorThreads) lastShutdownClean &= joinAndVerify(t, 700L);
        lastShutdownClean &= joinAndVerify(livenessInitThread, 700L);

        if (streamExecutor != null) {
            streamExecutor.shutdownNow();
            try {
                if (!streamExecutor.awaitTermination(1500L, TimeUnit.MILLISECONDS)) {
                    lastShutdownClean = false;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                lastShutdownClean = false;
            }
            streamExecutor = null;
        }

        if (lastShutdownClean) {
            monitor.recordEvent("STOP", "Shutdown verified: all simulation workers and analytics executor terminated.");
        } else {
            monitor.recordEvent("STOP-ERROR", "Shutdown incomplete: at least one worker did not terminate within its timeout.");
        }
    }

    private void interruptIfAlive(Thread thread) {
        if (thread != null && thread.isAlive()) thread.interrupt();
    }

    private boolean joinAndVerify(Thread thread, long timeoutMs) {
        if (thread == null || thread == Thread.currentThread()) return true;
        try {
            thread.join(timeoutMs);
            if (thread.isAlive()) {
                thread.interrupt();
                thread.join(500L);
            }
            boolean terminated = !thread.isAlive();
            if (!terminated) {
                monitor.recordEvent("THREAD-LEAK", thread.getName() + " is still alive after shutdown timeout.");
            }
            return terminated;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            monitor.recordEvent("THREAD-LEAK", "Shutdown interrupted while joining " + thread.getName());
            return false;
        }
    }

    public synchronized void resetSimulation() {
        boolean wasRunning = running;
        stopSimulation();
        parkingLot.resetLot();
        monitor.resetMonitor();
        if (wasRunning) startSimulation();
    }

    public void triggerBurst() {
        if (arrivalTask != null && running) {
            arrivalTask.triggerBurst();
            monitor.recordEvent("ADMIN", "Manual burst triggered.");
        }
    }

    public void runDeadlockTestNow() {
        Thread dt = new Thread(livenessController::runLockOrderingTest, "ManualDeadlockThread");
        dt.setDaemon(true);
        dt.start();
        joinAndVerify(dt, 2500L);
    }

    public List<String> getThreadStateSnapshot() {
        List<String> out = new ArrayList<>();
        appendThread(out, arrivalThread, "");
        for (Thread t : entryThreads) appendThread(out, t, "");
        appendThread(out, exitThread, "");
        int shown = 0;
        for (int i = 0; i < sensorThreads.size(); i++) {
            SlotStatus st = parkingLot.getSlots().get(i).getStatus();
            if (i < 6 || st != SlotStatus.AVAILABLE) {
                appendThread(out, sensorThreads.get(i), " [" + st + "]");
                shown++;
                if (shown >= 14) break;
            }
        }
        return out;
    }

    private void appendThread(List<String> out, Thread t, String suffix) {
        if (t == null) {
            out.add("• (Not started) : NOT_STARTED");
            return;
        }
        out.add(String.format("• %s (p=%d): %s%s", t.getName(), t.getPriority(), t.getState().name(), suffix));
    }
}
