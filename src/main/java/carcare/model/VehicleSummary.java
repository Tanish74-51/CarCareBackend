package CarCareBackend.src.main.java.carcare.model;

public record VehicleSummary(String registrationNumber, String manufacturer, String model, String vehicleType){
    public static VehicleSummary of(Vehicle vehicle){
        if(vehicle==null){
            return null;
        }
        return new VehicleSummary(vehicle.getRegistrationNumber(), vehicle.getManufacturer(), vehicle.getModel(), vehicle.getVehicleType());
    }
}