package CarCareBackend.src.main.java.carcare.controller;

import CarCareBackend.src.main.java.carcare.http.Request;
import CarCareBackend.src.main.java.carcare.http.Response;
import CarCareBackend.src.main.java.carcare.model.Vehicle;
import CarCareBackend.src.main.java.carcare.service.VehicleService;

import java.util.List;
import java.util.UUID;

import static CarCareBackend.src.main.java.carcare.config.Cache.*;

public class




VehicleController extends BaseController{

    private static final String USER_VEHICLES="UserVehicles";
    private static final String VEHICLE="Vehicle";

    private final VehicleService vehicleService=new VehicleService();


    private static String cacheKey(String entity,UUID id){
        return entity+"<"+id+">";
    }

    private void evictVehicle(UUID vehicleId,UUID userId){
        remove(cacheKey(USER_VEHICLES,userId));
        remove(cacheKey(VEHICLE,vehicleId));
    }

    @SuppressWarnings("unchecked")
    public Response getMyVehicles(Request request){
        UUID userId=request.getUserId();
        String key=cacheKey(USER_VEHICLES,userId);

        List<Vehicle> vehicles=(List<Vehicle>) getCached(key);
        if(vehicles==null){
            vehicles=List.copyOf(vehicleService.getUserVehicles(userId));
            addCache(key,vehicles);
        }
        return responseBuilder(200,vehicles);
    }

    public Response getVehicle(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        String key=cacheKey(VEHICLE,id);

        Vehicle vehicle=(Vehicle)getCached(key);
        if(vehicle==null){
            vehicle=vehicleService.getVehicle(id,userId);
            addCache(key,vehicle);
        }
        vehicleService.requireOwner(vehicle.getOwnerId(),userId);
        return responseBuilder(200,vehicle);
    }

    public Response createVehicle(Request request){
        UUID userId=request.getUserId();
        Vehicle created=vehicleService.createVehicle(
                revertToJson(request.getBody(),Vehicle.class),userId);
        evictVehicle(created.getId(),userId);
        return responseBuilder(201,created);
    }

    public Response replaceVehicle(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        Vehicle replaced=vehicleService.replaceVehicle(
                id,revertToJson(request.getBody(),Vehicle.class),userId);
        evictVehicle(id,userId);
        return responseBuilder(200,replaced);
    }

    public Response updateVehicle(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        Vehicle updated=vehicleService.updateVehicle(id,request.getBody(),userId);
        evictVehicle(id,userId);
        return responseBuilder(200,updated);
    }

    public Response deleteVehicle(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        vehicleService.deleteVehicle(id,userId);
        evictVehicle(id,userId);
        return responseBuilder(200,"Vehicle deleted successfully");
    }
}

