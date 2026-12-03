import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

// ReentrantLock protects the shared parking-record list.
public class ParkingManager {
    private final List<ParkingRecord> records = new ArrayList<>();
    private final Lock recordLock = new ReentrantLock();

    public void addRecord(ParkingRecord record) {
        recordLock.lock();
        try { records.add(record); }
        finally { recordLock.unlock(); }
    }
    public List<ParkingRecord> getRecords() {
        recordLock.lock();
        try { return Collections.unmodifiableList(new ArrayList<>(records)); }
        finally { recordLock.unlock(); }
    }
}
