package CarCareBackend.src.main.java.carcare.controller;
import CarCareBackend.src.main.java.carcare.http.Request;
import CarCareBackend.src.main.java.carcare.http.Response;
import CarCareBackend.src.main.java.carcare.model.Mechanic;
import CarCareBackend.src.main.java.carcare.model.User;
import CarCareBackend.src.main.java.carcare.service.MechanicService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static CarCareBackend.src.main.java.carcare.config.Cache.*;
public class MechanicController extends BaseController{
    private static final String ALL_MECHANICS="Mechanics<all>";
    private static final String MECHANIC="Mechanic";
    private final MechanicService mechanicService=new MechanicService();
    private static String mechanicKey(UUID id){
        return MECHANIC+"<"+id+">";
    }
    private void evictMechanic(UUID id){
        remove(ALL_MECHANICS);
        remove(mechanicKey(id));
    }
    @SuppressWarnings("unchecked")
    public Response getAllMechanics(Request request){
        List<Mechanic> mechanics=(List<Mechanic>) getCached(ALL_MECHANICS);
        if(mechanics==null){
            mechanics=List.copyOf(mechanicService.getAllMechanics());
            addCache(ALL_MECHANICS,mechanics);
        }
        return responseBuilder(200,mechanics);
    }
    public Response getMechanic(Request request){
        UUID id=extractId(request);
        String key=mechanicKey(id);
        Mechanic mechanic=(Mechanic) getCached(key);
        if(mechanic==null){
            mechanic=mechanicService.getMechanic(id);
            addCache(key,mechanic);
        }
        return responseBuilder(200,mechanic);
    }
    public Response register(Request request){
        User created=mechanicService.register(revertToJson(request.getBody(),MechanicService.Registration.class));
        return responseBuilder(201,Map.of("user",created,
                "message","Registered as a mechanic. Log in with your email and password, then send your application to a service centre."));
    }
    public Response createMechanic(Request request){
        Mechanic created=mechanicService.createMechanic(
                revertToJson(request.getBody(),Mechanic.class));
        remove(ALL_MECHANICS);
        return responseBuilder(201,created);
    }
    public Response replaceMechanic(Request request){
        UUID id=extractId(request);
        Mechanic replaced=mechanicService.replaceMechanic(
                id,revertToJson(request.getBody(),Mechanic.class));
        evictMechanic(id);
        return responseBuilder(200,replaced);
    }
    public Response updateMechanic(Request request){
        UUID id=extractId(request);
        Mechanic updated=mechanicService.updateMechanic(id,request.getBody());
        evictMechanic(id);
        return responseBuilder(200,updated);
    }
    public Response deleteMechanic(Request request){
        UUID id=extractId(request);
        mechanicService.deleteMechanic(id);
        evictMechanic(id);
        return responseBuilder(200,"Mechanic deleted successfully");
    }
}