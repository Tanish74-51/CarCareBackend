package CarCareBackend.src.main.java.carcare.controller;

import CarCareBackend.src.main.java.carcare.http.Request;
import CarCareBackend.src.main.java.carcare.http.Response;
import CarCareBackend.src.main.java.carcare.model.Ping;
import CarCareBackend.src.main.java.carcare.service.PingService;
import CarCareBackend.src.main.java.carcare.service.PingService.PingDetails;

import java.util.List;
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

    @SuppressWarnings("unchecked")
    public Response getMyPings(Request request){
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
        UUID userId=request.getUserId();
        PingDetails created=pingService.createPing(
                revertToJson(request.getBody(),Ping.class),userId);
        remove(listKey(userId));
        return responseBuilder(201,created);
    }

    public Response getPing(Request request){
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
        evictPing(id,userId);
        return responseBuilder(200,updated);
    }

    public Response completePing(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        PingDetails completed=pingService.completePing(id,userId);
        evictPing(id,userId);
        return responseBuilder(200,completed);
    }

    public Response cancelPing(Request request){
        UUID id=extractId(request);
        UUID userId=request.getUserId();
        PingDetails cancelled=pingService.cancelPing(id,userId);
        evictPing(id,userId);
        return responseBuilder(200,cancelled);
    }

    public Response getHelper(Request request){
        UUID id=extractId(request);
        return responseBuilder(200,pingService.getHelper(id,request.getUserId()));
    }
}