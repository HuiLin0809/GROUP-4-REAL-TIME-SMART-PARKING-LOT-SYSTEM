import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;

public class Main extends JFrame {
    private final ParkingLot parkingLot = new ParkingLot(30);
    private final ParkingManager parkingManager = new ParkingManager();
    private final BlockingQueue<Vehicle> entryQueue = new LinkedBlockingQueue<>();
    private final BlockingQueue<String> exitQueue = new LinkedBlockingQueue<>();
    private final JTextArea activityArea = new JTextArea();
    private final JLabel availableLabel = new JLabel();
    private final JLabel reservedLabel = new JLabel();
    private final JLabel occupiedLabel = new JLabel();
    private final JPanel spacesPanel = new JPanel(new GridLayout(5, 6, 8, 8));
    private final List<Thread> workerThreads = new ArrayList<>();
    private ScheduledExecutorService departureScheduler;
    private volatile boolean running;

    public Main() {
        super("Real-Time Smart Parking System - Admin Monitoring");
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setSize(1120, 780); setLocationRelativeTo(null); buildInterface(); refreshDisplay();
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { stopSimulation(); dispose(); System.exit(0); }
        });
    }
    private void buildInterface() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(new EmptyBorder(15, 15, 15, 15)); root.setBackground(new Color(245, 248, 250)); setContentPane(root);
        JLabel heading = new JLabel("REAL-TIME SMART PARKING SYSTEM | ADMIN MONITORING", SwingConstants.CENTER);
        heading.setFont(new Font("Arial", Font.BOLD, 22)); heading.setForeground(new Color(15, 75, 85)); root.add(heading, BorderLayout.NORTH);
        JPanel center = new JPanel(new BorderLayout(10, 10)); center.setOpaque(false);
        JPanel summary = new JPanel(new GridLayout(1, 3, 10, 0));
        summary.add(makeSummaryCard("AVAILABLE", availableLabel, new Color(30, 145, 90)));
        summary.add(makeSummaryCard("RESERVED", reservedLabel, new Color(220, 155, 35)));
        summary.add(makeSummaryCard("OCCUPIED", occupiedLabel, new Color(190, 65, 65))); center.add(summary, BorderLayout.NORTH);
        JPanel parkingBox = new JPanel(new BorderLayout()); parkingBox.setBorder(BorderFactory.createTitledBorder("30 Parking Spaces"));
        parkingBox.setBackground(Color.WHITE); spacesPanel.setBorder(new EmptyBorder(10, 10, 10, 10)); spacesPanel.setBackground(Color.WHITE);
        parkingBox.add(spacesPanel, BorderLayout.CENTER); center.add(parkingBox, BorderLayout.CENTER);
        JPanel right = new JPanel(new BorderLayout(8, 8)); right.setPreferredSize(new Dimension(350, 100));
        right.setBorder(BorderFactory.createTitledBorder("Live Entry and Exit Activity")); activityArea.setEditable(false);
        activityArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11)); right.add(new JScrollPane(activityArea), BorderLayout.CENTER); center.add(right, BorderLayout.EAST);
        root.add(center, BorderLayout.CENTER);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 8)); controls.setBackground(Color.WHITE);
        JButton start = new JButton("Start Simulation"), stop = new JButton("Stop Simulation");
        JButton analytics = new JButton("Parallel Stream Analysis"), test = new JButton("Concurrency Test"), deadlock = new JButton("Deadlock Demo");
        start.addActionListener(e -> startSimulation()); stop.addActionListener(e -> stopSimulation());
        analytics.addActionListener(e -> JOptionPane.showMessageDialog(this, new ParkingAnalytics(parkingLot, parkingManager).comparePerformance(), "Analytics", JOptionPane.INFORMATION_MESSAGE));
        test.addActionListener(e -> new Thread(() -> { String result = ParkingConcurrencyTest.runTest(); SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, result, "Concurrency Test", JOptionPane.INFORMATION_MESSAGE)); }).start());
        deadlock.addActionListener(e -> new Thread(() -> new LivenessDemo().demonstrateDeadlock()).start());
        controls.add(start); controls.add(stop); controls.add(analytics); controls.add(test); controls.add(deadlock); root.add(controls, BorderLayout.SOUTH);
        new javax.swing.Timer(400, e -> refreshDisplay()).start();
    }
    private JPanel makeSummaryCard(String title, JLabel value, Color color) {
        JPanel p = new JPanel(new GridLayout(2, 1)); p.setBackground(Color.WHITE); p.setBorder(BorderFactory.createLineBorder(new Color(220, 225, 230)));
        JLabel name = new JLabel(title, SwingConstants.CENTER); name.setFont(new Font("Arial", Font.BOLD, 13)); name.setForeground(color);
        value.setHorizontalAlignment(SwingConstants.CENTER); value.setFont(new Font("Arial", Font.BOLD, 25)); value.setForeground(color); p.add(name); p.add(value); return p;
    }
    private synchronized void startSimulation() {
        if (running) { log("Simulation is already running."); return; }
        running = true; departureScheduler = Executors.newScheduledThreadPool(2); workerThreads.clear();
        Thread generator = new Thread(new VehicleGenerator(entryQueue), "VehicleGenerator");
        generator.setPriority(Thread.NORM_PRIORITY); workerThreads.add(generator);
        for (int i = 1; i <= 2; i++) {
            EntryGateController gate = new EntryGateController("Entry Gate " + i, parkingLot, entryQueue, exitQueue, parkingManager, departureScheduler, this::log);
            Thread t = new Thread(gate, "EntryGate-" + i); t.setPriority(Thread.MAX_PRIORITY); workerThreads.add(t);
            ExitGate exit = new ExitGate("Exit Gate " + i, exitQueue, parkingLot, parkingManager, this::log);
            workerThreads.add(new Thread(exit, "ExitGate-" + i));
        }
        // One simulated sensor thread for each of the 30 parking spaces.
        for (int i = 1; i <= 30; i++) {
            ParkingSensor sensor = new ParkingSensor(i, i, parkingLot, this::log);
            workerThreads.add(new Thread(sensor, "ParkingSensor-" + i));
        }
        for (Thread t : workerThreads) t.start();
        log("Simulation started: vehicle generator, 2 entry gates, 2 exit gates and 30 sensor threads.");
        log("Entry gate priority is MAX_PRIORITY (a scheduling hint, not a guaranteed order).");
    }
    private synchronized void stopSimulation() {
        if (!running) return; running = false;
        for (Thread t : workerThreads) t.interrupt();
        if (departureScheduler != null) departureScheduler.shutdownNow();
        Thread joiner = new Thread(() -> {
            try { for (Thread t : workerThreads) t.join(); SwingUtilities.invokeLater(() -> log("All worker threads stopped: interrupt() and join() completed.")); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, "ThreadJoiner"); joiner.start();
    }
    private void refreshDisplay() {
        availableLabel.setText(String.valueOf(parkingLot.getAvailableCount()));
        reservedLabel.setText(String.valueOf(parkingLot.getReservedCount()));
        occupiedLabel.setText(String.valueOf(parkingLot.getOccupiedCount()));
        spacesPanel.removeAll();
        for (ParkingSpace space : parkingLot.getSpaces()) {
            ParkingStatus status = space.getStatus();
            Color color = status == ParkingStatus.AVAILABLE ? new Color(218, 244, 225) : status == ParkingStatus.RESERVED ? new Color(255, 239, 199) : new Color(250, 218, 218);
            String label = "P" + space.getSpaceId() + "\n" + status;
            JButton slot = new JButton("<html><center>P" + space.getSpaceId() + "<br>" + status + "</center></html>");
            slot.setFont(new Font("Arial", Font.BOLD, 11)); slot.setBackground(color); slot.setOpaque(true); slot.setBorderPainted(true);
            slot.setToolTipText("Vehicle: " + space.getVehicleId()); spacesPanel.add(slot);
        }
        spacesPanel.revalidate(); spacesPanel.repaint();
    }
    private void log(String message) {
        SwingUtilities.invokeLater(() -> { activityArea.append(java.time.LocalTime.now().withNano(0) + "  " + message + "\n"); activityArea.setCaretPosition(activityArea.getDocument().getLength()); });
    }
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> new Main().setVisible(true)); }
}
