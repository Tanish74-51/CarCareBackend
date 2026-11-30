package CarCareBackend.src.main.java.carcare.controller;

import CarCareBackend.src.main.java.carcare.http.Request;
import CarCareBackend.src.main.java.carcare.http.Response;
import CarCareBackend.src.main.java.carcare.model.Assistance;
import CarCareBackend.src.main.java.carcare.service.AssistanceService;
import CarCareBackend.src.main.java.carcare.service.AssistanceService.AssistanceDetails;

import java.util.List;
import java.util.UUID;

import static CarCareBackend.src.main.java.carcare.config.Cache.*;

public class AssistanceController extends BaseController{

    private static final String USER_REQUESTS="UserAssistanceRequests";
    private static final String REQUEST="AssistanceRequest";

    private final AssistanceService assistanceService=new AssistanceService();

    private static String listKey(UUID userId){
        return USER_REQUESTS+"<"+userId+">";
    }

    private static String requestKey(UUID requestId,UUID userId){
        return REQUEST+"<"+userId+","+requestId+">";
    }

    private void evictRequest(UUID requestId,UUID userId){
        remove(listKey(userId));
        remove(requestKey(requestId,userId));
    }

    @SuppressWarnings("unchecked")
    public Response getMyRequests(Request request){
        UUID userId=request.getUserId();
        String key=listKey(userId);

        List<Assistance> requests=(List<Assistance>) getCached(key);
        if(requests==null){
            requests=List.copyOf(assistanceService.getAssistanceRequests(userId));
            addCache(key,requests);
        }
        return responseBuilder(200,requests);
    }

    public Response getRequest(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        String key=requestKey(id,userId);

        AssistanceDetails details=(AssistanceDetails) getCached(key);
        if(details==null){
            details=assistanceService.getAssistanceDetails(id,userId);
            addCache(key,details);
        }
        return responseBuilder(200,details);
    }

    public Response createRequest(Request request){
        UUID userId=request.getUserId();
        AssistanceDetails created=assistanceService.createAssistanceRequest(
                revertToJson(request.getBody(),Assistance.class),userId);
        remove(listKey(userId));
        return responseBuilder(201,created);
    }

    public Response replaceRequest(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        AssistanceDetails replaced=assistanceService.replaceAssistanceRequest(
                id,revertToJson(request.getBody(),Assistance.class),userId);
        evictRequest(id,userId);
        return responseBuilder(200,replaced);
    }

    public Response updateRequest(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        AssistanceDetails updated=assistanceService.updateAssistanceRequest(id,request.getBody(),userId);
        evictRequest(id,userId);
        return responseBuilder(200,updated);
    }

    public Response cancelRequest(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        AssistanceDetails cancelled=assistanceService.cancelAssistanceRequest(id,userId);
        evictRequest(id,userId);
        return responseBuilder(200,cancelled);
    }

    public Response completeRequest(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        AssistanceDetails completed=assistanceService.completeAssistanceRequest(id,userId);
        evictRequest(id,userId);
        return responseBuilder(200,completed);
    }

    public Response getMechanic(Request request){
        UUID id=extractId(request);
        return responseBuilder(200,assistanceService.getMechanic(id,request.getUserId()));
    }

    public Response adminList(Request request){
        return responseBuilder(200,assistanceService.getAllRequests());
    }

    public Response adminUpdate(Request request){
        UUID id=extractId(request);
        return responseBuilder(200,assistanceService.adminUpdate(id,request.getBody()));
    }
}
