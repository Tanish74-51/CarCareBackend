package CarCareBackend.src.main.java.carcare.controller;
import CarCareBackend.src.main.java.carcare.http.Request;
import CarCareBackend.src.main.java.carcare.http.Response;
import CarCareBackend.src.main.java.carcare.model.Ping;
import CarCareBackend.src.main.java.carcare.service.PingService;
import CarCareBackend.src.main.java.carcare.service.PingService.PingDetails;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static CarCareBackend.src.main.java.carcare.config.Cache.*;
public class PingController extends BaseController{
    private static final String USER_PINGS="UserPings";
    private static final String PING="Ping";
    private final PingService pingService=new PingService();
    private static String listKey(UUID userId){
        return USER_PINGS+"<"+userId+">";
    }
    private static String pingKey(UUID pingId,UUID userId){
        return PING+"<"+userId+","+pingId+">";
    }
    private void evictPing(UUID pingId,UUID userId){
        remove(listKey(userId));
        remove(pingKey(pingId,userId));
    }
    private void evictBoth(Ping ping){
        evictPing(ping.getId(),ping.getUserId());
        if(ping.getAcceptedBy()!=null){
            evictPing(ping.getId(),ping.getAcceptedBy());
        }
    }
    private void expireStale(){
        for(Ping stale:pingService.expireStale()){
            evictPing(stale.getId(),stale.getUserId());
        }
    }
    @SuppressWarnings("unchecked")
    public Response getMyPings(Request request){
        expireStale();
        UUID userId=request.getUserId();
        String key=listKey(userId);
        List<Ping> pings=(List<Ping>) getCached(key);
        if(pings==null){
            pings=List.copyOf(pingService.getPings(userId));
            addCache(key,pings);
        }
        return responseBuilder(200,pings);
    }
    public Response createPing(Request request){
        expireStale();
        UUID userId=request.getUserId();
        PingDetails created=pingService.createPing(
                revertToJson(request.getBody(),Ping.class),userId);
        remove(listKey(userId));
        return responseBuilder(201,created);
    }
    public Response getPing(Request request){
        expireStale();
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        String key=pingKey(id,userId);
        PingDetails ping=(PingDetails) getCached(key);
        if(ping==null){
            ping=pingService.getPingDetails(id,userId);
            addCache(key,ping);
        }
        return responseBuilder(200,ping);
    }
    public Response updatePing(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        PingDetails updated=pingService.updatePing(id,request.getBody(),userId);
        evictBoth(updated.ping());
        return responseBuilder(200,updated);
    }
    public Response completePing(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        PingDetails completed=pingService.completePing(id,userId);
        evictBoth(completed.ping());
        return responseBuilder(200,completed);
    }
    public Response cancelPing(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        PingDetails cancelled=pingService.cancelPing(id,userId);
        evictBoth(cancelled.ping());
        return responseBuilder(200,cancelled);
    }

    public Response getOpenCount(Request request){
        expireStale();
        return responseBuilder(200,Map.of("count",pingService.countOpenPings(request.getUserId())));
    }
    public Response getOpenPings(Request request){
        expireStale();
        return responseBuilder(200,pingService.getOpenPings(request.getUserId()));
    }
    public Response acceptPing(Request request){
        expireStale();
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        PingDetails accepted=pingService.acceptPing(id,userId);
        evictBoth(accepted.ping());
        return responseBuilder(200,Map.of("message","You accepted this ping. The person's contact details are below.","ping",accepted));
    }
    public Response helperOnTheWay(Request request){
        return helperStep(request,"ACCEPTED","ON_THE_WAY","The person can see that you are on the way.");
    }
    public Response helperArrived(Request request){
        return helperStep(request,"ON_THE_WAY","ARRIVED","Marked as arrived. The person will mark the ping completed once it is fixed.");
    }
    private Response helperStep(Request request,String from,String to,String message){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        PingDetails step=pingService.helperStep(id,userId,from,to);
        evictBoth(step.ping());
        return responseBuilder(200,Map.of("message",message,"ping",step));
    }
    public Response getHelper(Request request){
        UUID id=extractId(request);
        return responseBuilder(200,pingService.getHelper(id,request.getUserId()));
    }
}