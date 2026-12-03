import java.util.List;
import java.util.stream.IntStream;

public class ParkingAnalytics {
    private final ParkingLot parkingLot;
    private final ParkingManager parkingManager;
    public ParkingAnalytics(ParkingLot lot, ParkingManager manager) {
        this.parkingLot = lot; this.parkingManager = manager;
    }
    public long calculateSequential() {
        return parkingLot.getSpaces().stream().filter(s -> s.getStatus() == ParkingStatus.OCCUPIED).count();
    }
    public long calculateParallel() {
        return parkingLot.getSpaces().parallelStream().filter(s -> s.getStatus() == ParkingStatus.OCCUPIED).count();
    }
    public String comparePerformance() {
        List<ParkingRecord> records = parkingManager.getRecords();
        long entries = records.parallelStream().filter(r -> r.getAction().equals("ENTERED")).count();
        long exits = records.parallelStream().filter(r -> r.getAction().equals("EXITED")).count();

        // Parallel streams decompose the source into tasks; reduce combines partial results.
        List<Integer> data = IntStream.rangeClosed(1, 300000).boxed().toList();
        long start = System.nanoTime();
        int sequentialResult = data.stream().filter(n -> n % 2 == 0)
                .map(n -> n * 2).reduce(0, (partialResult, value) -> partialResult + value, Integer::sum);
        long sequentialTime = System.nanoTime() - start;
        start = System.nanoTime();
        int parallelResult = data.parallelStream().filter(n -> n % 2 == 0)
                .map(n -> n * 2).reduce(0, (partialResult, value) -> partialResult + value, Integer::sum);
        long parallelTime = System.nanoTime() - start;

        return "PARKING ANALYTICS\n------------------------------\n"
                + "Entry records: " + entries + "\nExit records: " + exits
                + "\nTotal records: " + records.size()
                + "\n\nPipeline: filter -> map -> reduce"
                + "\nSequential result: " + sequentialResult
                + "\nParallel result: " + parallelResult
                + "\nSequential time: " + sequentialTime / 1_000_000.0 + " ms"
                + "\nParallel time: " + parallelTime / 1_000_000.0 + " ms"
                + "\n\nParallel streams split work into smaller tasks and merge partial results. "
                + "They are not guaranteed to be faster.";
    }
}
