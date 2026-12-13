package smartparking;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.util.List;

public class SmartParkingDashboard extends JFrame {
    private static final Color BG_APP = new Color(15, 23, 42);
    private static final Color BG_CARD = new Color(30, 41, 59);
    private static final Color BG_PANEL = new Color(248, 250, 252);
    private static final Color BORDER_SUBTLE = new Color(203, 213, 225);

    private static final Color AVAIL_BG = new Color(220, 252, 231);
    private static final Color AVAIL_BORDER = new Color(22, 163, 74);
    private static final Color OCC_BG = new Color(254, 226, 226);
    private static final Color OCC_BORDER = new Color(220, 38, 38);
    private static final Color EXIT_BG = new Color(224, 231, 255);
    private static final Color EXIT_BORDER = new Color(79, 70, 229);

    private final SimulationEngine engine;

    private final JLabel lblStatus = new JLabel("READY");
    private final JLabel lblTotal = new JLabel("30");
    private final JLabel lblAvail = new JLabel("30");
    private final JLabel lblOcc = new JLabel("0");
    private final JLabel lblExit = new JLabel("0");
    private final JLabel lblWait = new JLabel("0");
    private final JLabel lblRej = new JLabel("0");

    private final JComboBox<String> cmbPreset = new JComboBox<>(new String[]{
            "Demo Fill-Up (35–50s stay)",
            "Balanced (20–30s stay)",
            "Fast Stress (8–14s stay)"
    });
    private final JButton btnStart = new JButton("Start");
    private final JButton btnStop = new JButton("Stop");
    private final JButton btnReset = new JButton("Reset");
    private final JButton btnBurst = new JButton("Trigger Burst");
    private final JButton btnDeadlock = new JButton("Test Liveness");
    private final JButton btnStreams = new JButton("Run Parallel Streams");

    private final SlotCardPanel[] cards = new SlotCardPanel[ParkingLot.TOTAL_SPACES];
    private final GateGraphicPanel gateGraphic = new GateGraphicPanel();

    private final JLabel lblEntryGate = new JLabel("OPEN");
    private final JLabel lblExitGate = new JLabel("ACTIVE");
    private final JTextArea txtQueues = new JTextArea(6, 28);
    private final JTextArea txtThreads = new JTextArea(11, 32);
    private final JTextArea txtConcurrency = new JTextArea(7, 32);
    private final JTextArea txtLog = new JTextArea(9, 60);

    public SmartParkingDashboard(SimulationEngine engine) {
        super("Real-Time Smart Parking System — Admin Monitoring & Concurrency Dashboard");
        this.engine = engine;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1380, 870);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(new EmptyBorder(10, 10, 10, 10));
        root.setBackground(new Color(226, 232, 240));
        setContentPane(root);

        root.add(buildTop(), BorderLayout.NORTH);

        JPanel mid = new JPanel(new GridLayout(1, 2, 10, 10));
        mid.setOpaque(false);
        mid.add(buildSlotGrid());
        mid.add(buildRightSide());
        root.add(mid, BorderLayout.CENTER);

        root.add(buildBottomLog(), BorderLayout.SOUTH);

        cmbPreset.addActionListener(e -> applySelectedPreset());
        btnStart.addActionListener(e -> engine.startSimulation());
        btnStop.addActionListener(e -> engine.stopSimulation());
        btnReset.addActionListener(e -> engine.resetSimulation());
        btnBurst.addActionListener(e -> engine.triggerBurst());
        btnDeadlock.addActionListener(e -> engine.runDeadlockTestNow());
        btnStreams.addActionListener(e -> engine.getParkingLot().runParallelStreamAnalytics());

        refresh();
        new Timer(250, e -> refresh()).start();
    }

    private void applySelectedPreset() {
        int idx = cmbPreset.getSelectedIndex();
        ParkingLot lot = engine.getParkingLot();
        if (idx == 0) {
            lot.setTimingProfile(1500L, 35000L, 50000L, 2500L);
        } else if (idx == 1) {
            lot.setTimingProfile(2200L, 20000L, 30000L, 2000L);
        } else {
            lot.setTimingProfile(800L, 8000L, 14000L, 1200L);
        }
    }

    private JPanel buildTop() {
        JPanel top = new JPanel(new BorderLayout(8, 10));
        top.setBackground(BG_APP);
        top.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(51, 65, 85), 1, true),
                new EmptyBorder(12, 14, 12, 14)));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        JLabel iconBadge = new JLabel("[P]");
        iconBadge.setFont(new Font("SansSerif", Font.BOLD, 15));
        iconBadge.setForeground(new Color(56, 189, 248));
        iconBadge.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(56, 189, 248), 2, true),
                new EmptyBorder(2, 6, 2, 6)));

        JLabel title = new JLabel("REAL-TIME SMART PARKING SYSTEM");
        title.setFont(new Font("SansSerif", Font.BOLD, 17));
        title.setForeground(Color.WHITE);

        lblStatus.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblStatus.setOpaque(true);
        lblStatus.setBorder(new EmptyBorder(3, 10, 3, 10));

        left.add(iconBadge);
        left.add(title);
        left.add(lblStatus);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.setOpaque(false);
        cmbPreset.setFont(new Font("SansSerif", Font.PLAIN, 12));
        styleButton(btnStart, new Color(22, 163, 74), Color.WHITE);
        styleButton(btnStop, new Color(220, 38, 38), Color.WHITE);
        styleButton(btnReset, new Color(100, 116, 139), Color.WHITE);
        styleButton(btnBurst, new Color(37, 99, 235), Color.WHITE);
        styleButton(btnDeadlock, new Color(124, 58, 237), Color.WHITE);
        styleButton(btnStreams, new Color(13, 148, 136), Color.WHITE);

        right.add(cmbPreset);
        right.add(btnStart);
        right.add(btnStop);
        right.add(btnReset);
        right.add(btnBurst);
        right.add(btnDeadlock);
        right.add(btnStreams);

        top.add(left, BorderLayout.WEST);
        top.add(right, BorderLayout.EAST);

        JPanel strip = new JPanel(new GridLayout(1, 6, 8, 0));
        strip.setOpaque(false);
        strip.add(metric("TOTAL SLOTS", lblTotal, new Color(241, 245, 249), new Color(15, 23, 42)));
        strip.add(metric("AVAILABLE", lblAvail, AVAIL_BG, new Color(20, 83, 45)));
        strip.add(metric("OCCUPIED", lblOcc, OCC_BG, new Color(127, 29, 29)));
        strip.add(metric("EXITING", lblExit, EXIT_BG, new Color(30, 27, 75)));
        strip.add(metric("WAITING", lblWait, new Color(255, 237, 213), new Color(124, 45, 18)));
        strip.add(metric("REJECTED", lblRej, new Color(243, 232, 255), new Color(88, 28, 135)));
        top.add(strip, BorderLayout.SOUTH);

        return top;
    }

    private void styleButton(JButton btn, Color bg, Color fg) {
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
    }

    private JPanel metric(String title, JLabel val, Color bg, Color fg) {
        JPanel p = new JPanel(new GridLayout(2, 1));
        p.setBackground(bg);
        p.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(148, 163, 184), 1, true),
                new EmptyBorder(4, 6, 4, 6)));
        JLabel l = new JLabel(title, SwingConstants.CENTER);
        l.setFont(new Font("SansSerif", Font.BOLD, 10));
        l.setForeground(fg);
        val.setHorizontalAlignment(SwingConstants.CENTER);
        val.setFont(new Font("SansSerif", Font.BOLD, 18));
        val.setForeground(fg);
        p.add(l);
        p.add(val);
        return p;
    }

    private JPanel buildSlotGrid() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(10, 12, 10, 12)));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel h = new JLabel("Parking Bays (P01–P30 Sensor Threads: AVAILABLE -> OCCUPIED -> EXITING)");
        h.setFont(new Font("SansSerif", Font.BOLD, 14));
        h.setForeground(new Color(15, 23, 42));

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        legend.setOpaque(false);
        legend.add(makeLegendChip("AVAILABLE", AVAIL_BG, AVAIL_BORDER));
        legend.add(makeLegendChip("OCCUPIED", OCC_BG, OCC_BORDER));
        legend.add(makeLegendChip("EXITING", EXIT_BG, EXIT_BORDER));

        header.add(h, BorderLayout.WEST);
        header.add(legend, BorderLayout.EAST);
        panel.add(header, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(6, 5, 7, 7));
        grid.setOpaque(false);
        for (int i = 0; i < ParkingLot.TOTAL_SPACES; i++) {
            SlotCardPanel card = new SlotCardPanel(String.format("P%02d", i + 1));
            cards[i] = card;
            grid.add(card);
        }
        panel.add(grid, BorderLayout.CENTER);
        return panel;
    }

    private JLabel makeLegendChip(String text, Color bg, Color border) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 10));
        lbl.setOpaque(true);
        lbl.setBackground(bg);
        lbl.setForeground(new Color(15, 23, 42));
        lbl.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(border, 1, true),
                new EmptyBorder(1, 6, 1, 6)));
        return lbl;
    }

    private JPanel buildRightSide() {
        JPanel right = new JPanel(new GridLayout(2, 1, 8, 8));
        right.setOpaque(false);

        JPanel gateBox = new JPanel(new BorderLayout(6, 6));
        gateBox.setBackground(Color.WHITE);
        gateBox.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(10, 12, 10, 12)));

        JPanel gh = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        gh.setOpaque(false);
        JLabel gt = new JLabel("Entrance & Exit Gate Visual + Queues");
        gt.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblEntryGate.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblExitGate.setFont(new Font("SansSerif", Font.BOLD, 12));
        gh.add(gt);
        gh.add(new JLabel("Entry:"));
        gh.add(lblEntryGate);
        gh.add(new JLabel("Exit:"));
        gh.add(lblExitGate);

        JPanel gateSplit = new JPanel(new BorderLayout(8, 0));
        gateSplit.setOpaque(false);
        gateGraphic.setPreferredSize(new Dimension(210, 130));
        gateSplit.add(gateGraphic, BorderLayout.WEST);

        txtQueues.setEditable(false);
        txtQueues.setFont(new Font("Monospaced", Font.PLAIN, 12));
        txtQueues.setBackground(BG_PANEL);
        gateSplit.add(new JScrollPane(txtQueues), BorderLayout.CENTER);

        gateBox.add(gh, BorderLayout.NORTH);
        gateBox.add(gateSplit, BorderLayout.CENTER);

        JPanel concBox = new JPanel(new BorderLayout(6, 6));
        concBox.setBackground(Color.WHITE);
        concBox.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(10, 12, 10, 12)));
        JLabel ct = new JLabel("Concurrency, Thread States, Locks, Liveness & Streams");
        ct.setFont(new Font("SansSerif", Font.BOLD, 14));

        JSplitPane sp = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        sp.setResizeWeight(0.5);
        txtThreads.setEditable(false);
        txtThreads.setFont(new Font("Monospaced", Font.PLAIN, 11));
        txtThreads.setBackground(BG_PANEL);
        txtConcurrency.setEditable(false);
        txtConcurrency.setFont(new Font("Monospaced", Font.PLAIN, 11));
        txtConcurrency.setBackground(BG_PANEL);
        sp.setLeftComponent(new JScrollPane(txtThreads));
        sp.setRightComponent(new JScrollPane(txtConcurrency));

        concBox.add(ct, BorderLayout.NORTH);
        concBox.add(sp, BorderLayout.CENTER);

        right.add(gateBox);
        right.add(concBox);
        return right;
    }

    private JPanel buildBottomLog() {
        JPanel p = new JPanel(new BorderLayout(4, 4));
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(8, 12, 8, 12)));
        JLabel l = new JLabel("Real-Time Event, Gate & Synchronization Activity Log");
        l.setFont(new Font("SansSerif", Font.BOLD, 13));
        txtLog.setEditable(false);
        txtLog.setFont(new Font("Monospaced", Font.PLAIN, 11));
        txtLog.setBackground(BG_PANEL);
        p.add(l, BorderLayout.NORTH);
        p.add(new JScrollPane(txtLog), BorderLayout.CENTER);
        return p;
    }

    private void refresh() {
        ParkingLot lot = engine.getParkingLot();
        ConcurrencyMonitor mon = engine.getMonitor();

        int av = lot.getAvailableCount();
        int oc = lot.getOccupiedCount();
        int ex = lot.getExitingCount();
        int wa = lot.getWaitingQueueSize();
        int rj = lot.getTotalRejected();

        lblTotal.setText(String.valueOf(ParkingLot.TOTAL_SPACES));
        lblAvail.setText(String.valueOf(av));
        lblOcc.setText(String.valueOf(oc));
        lblExit.setText(String.valueOf(ex));
        lblWait.setText(String.valueOf(wa));
        lblRej.setText(String.valueOf(rj));

        if (!engine.isRunning()) {
            lblStatus.setText("STOPPED");
            lblStatus.setBackground(new Color(226, 232, 240));
            lblStatus.setForeground(new Color(30, 41, 59));
        } else if (av == 0) {
            lblStatus.setText("FULL (GATE CLOSED)");
            lblStatus.setBackground(new Color(254, 202, 202));
            lblStatus.setForeground(new Color(153, 27, 27));
        } else {
            lblStatus.setText("MONITORING ACTIVE");
            lblStatus.setBackground(new Color(187, 247, 208));
            lblStatus.setForeground(new Color(22, 101, 52));
        }

        lblEntryGate.setText(lot.isGateOpen() ? "OPEN" : "CLOSED (LOT FULL)");
        lblEntryGate.setForeground(lot.isGateOpen() ? new Color(22, 101, 52) : new Color(185, 28, 28));
        lblExitGate.setText(lot.isExitGateActive() ? "ACTIVE" : "PAUSED");

        gateGraphic.updateState(lot.isGateOpen(), lot.getEntryQueueSize(), wa, ex);

        List<ParkingSlot> slots = lot.getSlots();
        for (int i = 0; i < slots.size(); i++) {
            ParkingSlot s = slots.get(i);
            cards[i].updateSlot(s);
        }

        txtQueues.setText(
                "Entry Queue (" + lot.getEntryQueueSize() + "): " + lot.getEntryQueueSnapshot() + "\n" +
                "Waiting Queue (" + wa + "/" + ParkingLot.MAX_WAITING_QUEUE + "): " + lot.getWaitingQueueSnapshot() + "\n" +
                "Admitted: " + lot.getTotalAdmitted() + " | Exited: " + lot.getTotalExited() + " | Rejected: " + rj + "\n" +
                "Recent Exited: " + lot.getRecentExitedSnapshot() + "\n" +
                "Recent Rejected: " + lot.getRecentRejectedSnapshot() + "\n"
        );

        StringBuilder tb = new StringBuilder("THREAD STATES:\n");
        for (String line : engine.getThreadStateSnapshot()) tb.append(line).append("\n");
        txtThreads.setText(tb.toString());

        txtConcurrency.setText(
                "Lock Holder: " + mon.getActiveLockHolder() + "\n" +
                "Purpose: " + mon.getCurrentLockPurpose() + "\n" +
                "Sync Entries: " + mon.getSyncCriticalEntries() + " | Lock Acq: " + mon.getLockAcquisitions() + "\n" +
                "Lock Queue Len: " + mon.getOperationLock().getQueueLength() + "\n" +
                "Liveness: " + mon.getLastLivenessStatus() + "\n" +
                "Parallel Streams:\n" + mon.getLastParallelStreamSummary() + "\n"
        );

        StringBuilder lb = new StringBuilder();
        for (String ev : mon.getRecentEvents(40)) lb.append(ev).append("\n");
        txtLog.setText(lb.toString());
    }

    /** Custom-painted parking bay card with car graphic when OCCUPIED or EXITING. */
    private static class SlotCardPanel extends JPanel {
        private final String slotCode;
        private SlotStatus status = SlotStatus.AVAILABLE;
        private String infoText = "FREE";

        SlotCardPanel(String slotCode) {
            this.slotCode = slotCode;
            setOpaque(true);
            setBackground(AVAIL_BG);
            setBorder(new LineBorder(AVAIL_BORDER, 1, true));
        }

        void updateSlot(ParkingSlot s) {
            this.status = s.getStatus();
            Vehicle v = s.getCurrentVehicle();
            switch (status) {
                case AVAILABLE -> {
                    setBackground(AVAIL_BG);
                    setBorder(new LineBorder(AVAIL_BORDER, 1, true));
                    infoText = "FREE";
                }
                case OCCUPIED -> {
                    setBackground(OCC_BG);
                    setBorder(new LineBorder(OCC_BORDER, 2, true));
                    infoText = (v != null ? v.getPlateNumber() : "CAR") + " (" + s.getRemainingStaySeconds() + "s)";
                }
                case EXITING -> {
                    setBackground(EXIT_BG);
                    setBorder(new LineBorder(EXIT_BORDER, 2, true));
                    infoText = "EXIT " + (v != null ? v.getPlateNumber() : "CAR");
                }
            }
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            g2.setFont(new Font("SansSerif", Font.BOLD, 11));
            g2.setColor(new Color(15, 23, 42));
            g2.drawString(slotCode, 6, 13);

            g2.setFont(new Font("SansSerif", Font.BOLD, 9));
            if (status == SlotStatus.AVAILABLE) {
                g2.setColor(new Color(21, 128, 61));
                g2.drawString("AVAIL", w - 34, 13);
            } else if (status == SlotStatus.OCCUPIED) {
                g2.setColor(new Color(185, 28, 28));
                g2.drawString("OCC", w - 26, 13);
                drawMiniCar(g2, (w - 28) / 2, 16, 28, 12, new Color(220, 38, 38));
            } else {
                g2.setColor(new Color(67, 56, 202));
                g2.drawString("EXIT", w - 27, 13);
                drawMiniCar(g2, (w - 28) / 2, 16, 28, 12, new Color(79, 70, 229));
            }

            g2.setFont(new Font("Monospaced", Font.BOLD, 9));
            g2.setColor(new Color(30, 41, 59));
            FontMetrics fm = g2.getFontMetrics();
            int tx = Math.max(4, (w - fm.stringWidth(infoText)) / 2);
            g2.drawString(infoText, tx, h - 5);

            g2.dispose();
        }

        private void drawMiniCar(Graphics2D g2, int x, int y, int cw, int ch, Color bodyColor) {
            g2.setColor(bodyColor);
            g2.fillRoundRect(x, y + 2, cw, ch - 3, 5, 5);
            g2.setColor(new Color(255, 255, 255, 190));
            g2.fillRoundRect(x + 5, y + 4, cw - 10, Math.max(3, ch - 7), 3, 3);
            g2.setColor(new Color(15, 23, 42));
            g2.fillOval(x + 3, y + ch - 3, 5, 5);
            g2.fillOval(x + cw - 8, y + ch - 3, 5, 5);
        }
    }

    /** Custom diagram showing Entry Gate arm (OPEN/CLOSED) and queue car counts. */
    private static class GateGraphicPanel extends JPanel {
        private boolean gateOpen = true;
        private int entryQ = 0;
        private int waitQ = 0;
        private int exitingCount = 0;

        GateGraphicPanel() {
            setBackground(BG_CARD);
            setBorder(new LineBorder(new Color(51, 65, 85), 1, true));
        }

        void updateState(boolean gateOpen, int entryQ, int waitQ, int exitingCount) {
            this.gateOpen = gateOpen;
            this.entryQ = entryQ;
            this.waitQ = waitQ;
            this.exitingCount = exitingCount;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setFont(new Font("SansSerif", Font.BOLD, 11));
            g2.setColor(Color.WHITE);
            g2.drawString("ENTRY GATE BARRIER", 12, 18);

            // Gate post
            g2.setColor(new Color(148, 163, 184));
            g2.fillRect(24, 34, 10, 42);

            // Barrier arm
            g2.setStroke(new BasicStroke(4f));
            if (gateOpen) {
                g2.setColor(new Color(34, 197, 94));
                g2.drawLine(34, 38, 92, 18); // Raised = OPEN
            } else {
                g2.setColor(new Color(239, 68, 68));
                g2.drawLine(34, 42, 125, 42); // Horizontal = CLOSED
            }

            g2.setFont(new Font("SansSerif", Font.BOLD, 11));
            g2.setColor(gateOpen ? new Color(74, 222, 128) : new Color(248, 113, 113));
            g2.drawString(gateOpen ? "GATE: OPEN" : "GATE: CLOSED", 12, 92);

            g2.setFont(new Font("Monospaced", Font.PLAIN, 10));
            g2.setColor(new Color(203, 213, 225));
            g2.drawString("EntryQ:" + entryQ + " WaitQ:" + waitQ, 12, 110);
            g2.drawString("Exiting Bays: " + exitingCount, 12, 123);

            g2.dispose();
        }
    }
}
