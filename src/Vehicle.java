public class Vehicle {
    private final String vehicleId;
    public Vehicle(String vehicleId) { this.vehicleId = vehicleId; }
    public String getVehicleId() { return vehicleId; }
    @Override public String toString() { return vehicleId; }
}
