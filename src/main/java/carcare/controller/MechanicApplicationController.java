package CarCareBackend.src.main.java.carcare.controller;
import CarCareBackend.src.main.java.carcare.http.Request;
import CarCareBackend.src.main.java.carcare.http.Response;
import CarCareBackend.src.main.java.carcare.service.MechanicApplicationService;
import CarCareBackend.src.main.java.carcare.service.MechanicApplicationService.ApplyRequest;
import java.util.UUID;


public class MechanicApplicationController extends BaseController{
    private final MechanicApplicationService applicationService=new MechanicApplicationService();
    public Response apply(Request request){
        ApplyRequest apply=revertToJson(request.getBody(), ApplyRequest.class);
        return responseBuilder(201, applicationService.apply(request.getUserId(), apply));
    }
    public Response getMyApplications(Request request){
        return responseBuilder(200, applicationService.getMyApplications(request.getUserId()));
    }
    public Response acceptInterview(Request request){
        UUID id=extractId(request);
        return responseBuilder(200, applicationService.respondToInterview(id, request.getUserId(), true));
    }
    public Response declineInterview(Request request){
        UUID id=extractId(request);
        return responseBuilder(200, applicationService.respondToInterview(id, request.getUserId(), false));
    }
    public Response withdraw(Request request){
        UUID id=extractId(request);
        return responseBuilder(200, applicationService.withdraw(id, request.getUserId()));
    }
}