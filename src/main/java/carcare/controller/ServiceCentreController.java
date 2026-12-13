package CarCareBackend.src.main.java.carcare.controller;
import CarCareBackend.src.main.java.carcare.http.Request;
import CarCareBackend.src.main.java.carcare.http.Response;
import CarCareBackend.src.main.java.carcare.http.Sessions;
import CarCareBackend.src.main.java.carcare.model.ServiceCentre;
import CarCareBackend.src.main.java.carcare.model.User;
import CarCareBackend.src.main.java.carcare.service.MechanicApplicationService;
import CarCareBackend.src.main.java.carcare.service.MechanicApplicationService.Decision;
import CarCareBackend.src.main.java.carcare.service.ServiceCentreService;
import CarCareBackend.src.main.java.carcare.service.ServiceCentreService.Registration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static CarCareBackend.src.main.java.carcare.config.Cache.*;
public class ServiceCentreController extends BaseController{
    private static final String ALL_CENTRES="ServiceCentres<all>";
    private static final String CENTRE="ServiceCentre";
    private static final String ALL_MECHANICS="Mechanics<all>";
    private final ServiceCentreService serviceCentreService=new ServiceCentreService();
    private final MechanicApplicationService applicationService=new MechanicApplicationService();
    private final UserController userController=new UserController();
    private static String cacheKey(String entity,UUID id){
        return entity+"<"+id+">";
    }
    private void evictCentre(UUID id){
        remove(ALL_CENTRES);
        remove(cacheKey(CENTRE,id));
    }
    @SuppressWarnings("unchecked")
    public Response getAllServiceCentres(Request request){
        List<ServiceCentre> centres=(List<ServiceCentre>) getCached(ALL_CENTRES);
        if(centres==null){
            centres=List.copyOf(serviceCentreService.getAllServiceCentres());
            addCache(ALL_CENTRES,centres);
        }
        return responseBuilder(200,centres);
    }
    public Response getServiceCentre(Request request){
        UUID id=extractId(request);
        String key=cacheKey(CENTRE,id);
        ServiceCentre centre=(ServiceCentre) getCached(key);
        if(centre==null){
            centre=serviceCentreService.getServiceCentre(id);
            addCache(key,centre);
        }
        return responseBuilder(200,centre);
    }
    public Response getVerifiedServiceCentres(Request request){
        return responseBuilder(200,serviceCentreService.getServiceCentresByVerified(true));
    }
    public Response getUnverifiedServiceCentres(Request request){
        return responseBuilder(200,serviceCentreService.getServiceCentresByVerified(false));
    }
    public Response getUnverifiedCount(Request request){
        return responseBuilder(200,Map.of("count",serviceCentreService.getServiceCentresByVerified(false).size()));
    }
    public Response getVerificationStatus(Request request){
        return responseBuilder(200,serviceCentreService.getVerificationStatus(request.getUserId()));
    }
    public boolean isOwnerVerified(UUID ownerUserId){
        return serviceCentreService.isOwnerVerified(ownerUserId);
    }
    public Response verifyServiceCentre(Request request){
        UUID id=extractId(request);
        ServiceCentre verified=serviceCentreService.verify(id);
        evictCentre(id);
        return responseBuilder(200,verified);
    }
    public Response replaceServiceCentre(Request request){
        UUID id=extractId(request);
        ServiceCentre replaced=serviceCentreService.replaceServiceCentre(
                id,revertToJson(request.getBody(),ServiceCentre.class));
        evictCentre(id);
        return responseBuilder(200,replaced);
    }
    public Response updateServiceCentre(Request request){
        UUID id=extractId(request);
        ServiceCentre updated=serviceCentreService.updateServiceCentre(id,request.getBody());
        evictCentre(id);
        return responseBuilder(200,updated);
    }
    public Response deleteServiceCentre(Request request){
        UUID id=extractId(request);
        serviceCentreService.deleteServiceCentre(id);
        evictCentre(id);
        return responseBuilder(200,"Service centre deleted successfully");
    }
    public Response register(Request request){
        ServiceCentre centre=serviceCentreService.register(revertToJson(request.getBody(),Registration.class));
        remove(ALL_CENTRES);
        return responseBuilder(201,Map.of(
                "centre",centre,
                "message","Registered. An administrator must verify your service centre before you can use it. Log in with your centre email and the password you chose to check your verification status."));
    }
    public Response getApplications(Request request){
        return responseBuilder(200,applicationService.getApplications(request.getUserId()));
    }
    public Response decideApplication(Request request){
        UUID id=extractId(request);
        Decision decision=applicationService.decide(id,request.getUserId(),request.getBody());
        if(decision.roleChanged()){
            UUID applicantId=decision.view().application().getApplicantUserId();
            Sessions.updateRole(applicantId,User.MECHANIC);
            userController.evictUser(applicantId);
            remove(ALL_MECHANICS);
        }
        return responseBuilder(200,decision.view());
    }
    public Response getMechanics(Request request){
        return responseBuilder(200,serviceCentreService.getMechanics(request.getUserId()));
    }
    public Response removeMechanic(Request request){
        UUID id=extractId(request);
        UUID formerMechanicUser=serviceCentreService.removeMechanic(id,request.getUserId());
        if(formerMechanicUser!=null){
            Sessions.updateRole(formerMechanicUser,User.APPLICANT);
            userController.evictUser(formerMechanicUser);
        }
        remove(ALL_MECHANICS);
        return responseBuilder(200,"Mechanic removed");
    }
    public Response getNearby(Request request){
        HashMap<String,String> parameters=extractParameters(request);
        return responseBuilder(200,serviceCentreService.findNearby(
                request.getUserId(),parameters.get("city"),parameters.get("state")));
    }
}