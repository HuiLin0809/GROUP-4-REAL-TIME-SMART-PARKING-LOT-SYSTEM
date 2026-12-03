import java.util.concurrent.CountDownLatch;

public class LivenessDemo {
    // Demonstrates deadlock safely using daemon threads so the application can still close.
    public void demonstrateDeadlock() {
        Object lockA = new Object();
        Object lockB = new Object();
        CountDownLatch ready = new CountDownLatch(2);
        Thread first = new Thread(() -> {
            synchronized (lockA) {
                ready.countDown(); await(ready);
                synchronized (lockB) { System.out.println("Thread 1 acquired both locks"); }
            }
        }, "Deadlock-Thread-1");
        Thread second = new Thread(() -> {
            synchronized (lockB) {
                ready.countDown(); await(ready);
                synchronized (lockA) { System.out.println("Thread 2 acquired both locks"); }
            }
        }, "Deadlock-Thread-2");
        first.setDaemon(true); second.setDaemon(true);
        first.start(); second.start();
        try { first.join(1000); second.join(1000); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        System.out.println("Deadlock demonstration: both daemon threads are blocked waiting for each other's lock.");
    }
    private void await(CountDownLatch latch) {
        try { latch.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
