import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public class ParkingConcurrencyTest {
    public static String runTest() {
        ParkingLot lot = new ParkingLot(30);
        int requestCount = 50;
        CountDownLatch ready = new CountDownLatch(requestCount);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(requestCount);
        AtomicInteger successful = new AtomicInteger(0);
        List<Thread> threads = new ArrayList<>();

        for (int i = 1; i <= requestCount; i++) {
            final int id = i;
            Thread thread = new Thread(() -> {
                ready.countDown();
                try {
                    start.await();
                    int assignedSpace = lot.reserveAvailableSpace(new Vehicle("TEST" + id));
                    if (assignedSpace != -1) successful.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }, "Test-Vehicle-" + id);
            threads.add(thread);
            thread.start();
        }

        try {
            ready.await();
            start.countDown();
            done.await();
            for (Thread thread : threads) thread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Concurrency test was interrupted.";
        }

        int reserved = lot.getReservedCount();
        boolean passed = successful.get() == 30 && reserved == 30 && reserved <= lot.getTotalCount();
        return "CONCURRENCY TEST\n------------------------------\n"
                + "Simultaneous vehicle requests: " + requestCount + "\n"
                + "Successful reservations: " + successful.get() + "\n"
                + "Reserved spaces: " + reserved + "\n"
                + "Maximum capacity: " + lot.getTotalCount() + "\n\n"
                + (passed ? "TEST PASSED: capacity was not exceeded." : "TEST FAILED: check allocation logic.");
    }

    public static void main(String[] args) {
        System.out.println(runTest());
    }
}
