package CarCareBackend.src.main.java.carcare.controller;
import CarCareBackend.src.main.java.carcare.http.Request;
import CarCareBackend.src.main.java.carcare.http.Response;
import CarCareBackend.src.main.java.carcare.model.ServiceVisit;
import CarCareBackend.src.main.java.carcare.service.ServiceVisitService;
import CarCareBackend.src.main.java.carcare.service.ServiceVisitService.CentreVisit;
import CarCareBackend.src.main.java.carcare.service.ServiceVisitService.VisitDetails;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static CarCareBackend.src.main.java.carcare.config.Cache.*;
public class ServiceVisitController extends BaseController{
    private static final String USER_VISITS="UserServiceVisits";
    private static final String VISIT="ServiceVisit";
    private final ServiceVisitService serviceVisitService=new ServiceVisitService();
    private static String cacheKey(String entity,UUID id){
        return entity+"<"+id+">";
    }
    private static String visitKey(UUID visitId,UUID userId){
        return VISIT+"<"+userId+","+visitId+">";
    }
    private void evictVisit(UUID visitId,UUID userId){
        remove(cacheKey(USER_VISITS,userId));
        remove(visitKey(visitId,userId));
    }
    @SuppressWarnings("unchecked")
    public Response getMyServiceVisits(Request request){
        UUID userId=request.getUserId();
        String key=cacheKey(USER_VISITS,userId);
        List<VisitDetails> visits=(List<VisitDetails>) getCached(key);
        if(visits==null){
            visits=List.copyOf(serviceVisitService.getServiceVisits(userId));
            addCache(key,visits);
        }
        return responseBuilder(200,visits);
    }
    public Response getServiceVisit(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        String key=visitKey(id,userId);
        VisitDetails visit=(VisitDetails) getCached(key);
        if(visit==null){
            visit=serviceVisitService.getServiceVisitDetails(id,userId);
            addCache(key,visit);
        }
        return responseBuilder(200,visit);
    }
    public Response createServiceVisit(Request request){
        UUID userId=request.getUserId();
        VisitDetails created=serviceVisitService.createServiceVisit(
                revertToJson(request.getBody(),ServiceVisit.class),userId);
        remove(cacheKey(USER_VISITS,userId));
        return responseBuilder(201,created);
    }
    public Response replaceServiceVisit(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        VisitDetails replaced=serviceVisitService.replaceServiceVisit(
                id,revertToJson(request.getBody(),ServiceVisit.class),userId);
        evictVisit(id,userId);
        return responseBuilder(200,replaced);
    }
    public Response updateServiceVisit(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        VisitDetails updated=serviceVisitService.updateServiceVisit(id,request.getBody(),userId);
        evictVisit(id,userId);
        return responseBuilder(200,updated);
    }
    public Response deleteServiceVisit(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        serviceVisitService.deleteServiceVisit(id,userId);
        evictVisit(id,userId);
        return responseBuilder(200,"Service visit deleted successfully");
    }

    public Response getCentreVisits(Request request){
        return responseBuilder(200,serviceVisitService.getCentreVisits(request.getUserId()));
    }
    public Response centreUpdate(Request request){
        UUID id=extractId(request);
        CentreVisit updated=serviceVisitService.centreUpdate(id,request.getUserId(),request.getBody());
        if(updated.customer()!=null){
            evictVisit(id,updated.customer().id());
        }
        return responseBuilder(200,updated);
    }
    public Response assignMechanic(Request request){
        UUID id=extractId(request);
        CentreVisit updated=serviceVisitService.assignMechanic(id,request.getUserId(),
                revertToJson(request.getBody(),ServiceVisit.class).getMechanicId());
        if(updated.customer()!=null){
            evictVisit(id,updated.customer().id());
        }
        return responseBuilder(200,updated);
    }
    public Response markWorkDone(Request request){
        UUID id=extractId(request);
        CentreVisit done=serviceVisitService.markWorkDone(id,request.getUserId());
        if(done.customer()!=null){
            evictVisit(id,done.customer().id());
        }
        return responseBuilder(200,Map.of("message","The centre has been told that the work is done.","job",done));
    }
    public Response getMechanicVisits(Request request){
        return responseBuilder(200,serviceVisitService.getMechanicVisits(request.getUserId()));
    }
    public Response adminList(Request request){
        return responseBuilder(200,serviceVisitService.getAllServiceVisits());
    }
    public Response adminUpdate(Request request){
        UUID id=extractId(request);
        return responseBuilder(200,serviceVisitService.adminUpdate(id,request.getBody()));
    }
}