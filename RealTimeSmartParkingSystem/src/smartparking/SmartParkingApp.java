package smartparking;

import javax.swing.SwingUtilities;

public class SmartParkingApp {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            SimulationEngine engine = new SimulationEngine();
            new SmartParkingDashboard(engine).setVisible(true);
            engine.startSimulation();
        });
    }
}
