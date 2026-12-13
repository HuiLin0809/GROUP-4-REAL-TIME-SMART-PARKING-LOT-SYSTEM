# Real-Time Smart Parking System (Final Concurrency-Fixed Version)

## Run in VS Code
1. Extract this ZIP file.
2. Open the `RealTimeSmartParkingSystem` folder in VS Code with the **Extension Pack for Java** installed.
3. Open `src/smartparking/SmartParkingApp.java` and click **Run** to launch the administrator dashboard.
4. Open `src/smartparking/ConcurrencyTestSuite.java` and click **Run** to execute the automated concurrency tests.

No login feature is required. The administrator dashboard is retained for the project demonstration.

## Demonstration features
- 30 parking spaces monitored by separate sensor threads.
- Arrival generator and two entry gate workers.
- Waiting queue, full-lot handling and rejected vehicles.
- Exit processing and automatic admission from the waiting queue.
- Live thread-state, synchronization, lock and liveness information.
- Liveness test and parallel-stream analytics controls.

## Concurrency implementation notes
- `ParkingLot.processVehicleEntry()` is `synchronized`. It protects the shared slot-allocation and waiting-queue critical section.
- The entry queue is consistently protected by the fair `ReentrantLock` from enqueue, dequeue, size and snapshot operations.
- `ParkingSlot` state fields are `volatile` for visibility to sensor, exit and dashboard threads. State transitions are performed through synchronized `ParkingLot` methods.
- The liveness demonstration uses the application’s actual fair locks: `operationLock` protects the entry queue and `eventLogLock` protects the shared event log. It first coordinates two workers to request these locks in opposite order; timed `tryLock()` calls expose and bound the circular-wait risk without leaving a permanent deadlock. It then verifies the normal consistent `operationLock -> eventLogLock` order.
- The liveness status is only reported as successful if both phases complete and all demonstration workers terminate. A timeout or interruption is reported as `FAILED`.
- Shutdown interrupts and joins the arrival generator, entry workers, exit worker, 30 sensor threads and liveness initializer. The scheduled analytics executor is also shut down and awaited. Incomplete shutdown is logged as `STOP-ERROR`.
- The automated test suite uses explicit checks; it does not depend on Java `assert` or the `-ea` option.

## What the expanded test suite verifies
1. **Synchronized slot allocation:** 45 workers are released from a start barrier together to compete for the 30 shared spaces. Tests verify 30 unique allocated vehicles, a maximum capacity of 30, 10 waiting vehicles, five rejected vehicles and 45 entries into the synchronized critical section.
2. **Entry queue safety:** four producer threads enqueue 100 vehicles; three consumer threads retrieve every vehicle exactly once.
3. **Lock-timeout handling:** a deliberately held queue lock causes a timed-out vehicle to be marked `REJECTED` and counted.
4. **Liveness:** opposite ordering of the real entry-queue and event-log locks demonstrates circular-wait risk, timed acquisition prevents permanent deadlock, and the application’s consistent lock order completes successfully. Failed outcomes cannot be labelled successful.
5. **Repeated lifecycle:** the simulation starts and stops three times, verifying that all workers and the scheduled analytics executor terminate on each cycle.

The suite currently performs **79 explicit checks**. It was run successfully 10 consecutive times during verification.

## Compile and run from a terminal
From the `RealTimeSmartParkingSystem` folder:

```bash
javac -d out src/smartparking/*.java
java -cp out smartparking.SmartParkingApp
java -cp out smartparking.ConcurrencyTestSuite
```
