REAL-TIME SMART PARKING SYSTEM - ADMIN MONITORING VERSION

REQUIREMENTS: JDK 17 or newer; IntelliJ IDEA.

OPEN IN INTELLIJ
1. Extract the ZIP.
2. IntelliJ: File > Open > select the SmartParkingSystem folder.
3. If prompted, configure JDK 17 or newer.
4. This project uses the default package: keep all .java files directly inside src.
5. Open src/Main.java and click the green Run icon beside main().
6. To run the separate test, open src/ParkingConcurrencyTest.java and run its main().

ADMIN INTERFACE
- Start Simulation: generates vehicles automatically. No driver interaction is required.
- 2 entry-gate worker threads process vehicle requests.
- 2 exit-gate worker threads process scheduled departures.
- 30 sensor threads monitor the 30 parking spaces and change RESERVED to OCCUPIED.
- The dashboard refreshes parking counts and slot colours every 400 ms.
- Stop Simulation interrupts workers, shuts down the scheduler and joins worker threads.
- Other buttons run parallel-stream analysis, concurrency testing and a separate deadlock demonstration.

PHASE 2 MAPPING
a. Runnable/Thread: VehicleGenerator, EntryGateController, ExitGate, ParkingSensor.
b. Thread influencing: entry threads use setPriority(MAX_PRIORITY); priority is only a scheduling hint.
c. Joining: Main.stopSimulation() calls join() for worker threads.
d. Liveness: LivenessDemo intentionally creates a deadlock with two daemon threads, isolated from the app.
e. Synchronization: synchronized methods in ParkingLot and synchronized accessors in ParkingSpace.
f. Lock: ParkingLot uses ReentrantLock for atomic check-and-reserve; ParkingManager uses ReentrantLock for records.
g. Parallel streams: ParkingAnalytics uses parallelStream(), filter(), map(), reduce()/count(), and compares sequential/parallel timing on the same dataset. Parallel streams split work and combine partial results internally; not guaranteed faster.
h. Testing: ParkingConcurrencyTest starts 50 requests together and checks that capacity remains exactly 30.
Interrupt: Stop Simulation calls interrupt() on worker threads.

SCOPE NOTES
- This is a software simulation, not physical sensors or a real gate.
- The admin is the only interface user. Vehicles are generated and depart automatically.
- Data is stored in memory and resets when the program restarts.
- This is a real-time-style simulation, not a hard real-time system.
