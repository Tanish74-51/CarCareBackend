package CarCareBackend.src.main.java.carcare.controller;

import CarCareBackend.src.main.java.carcare.http.Request;
import CarCareBackend.src.main.java.carcare.http.Response;
import CarCareBackend.src.main.java.carcare.model.ServiceCentre;
import CarCareBackend.src.main.java.carcare.service.ServiceCentreService;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static CarCareBackend.src.main.java.carcare.config.Cache.*;

public class ServiceCentreController extends BaseController{

    private static final String ALL_CENTRES="ServiceCentres<all>";
    private static final String CENTRE="ServiceCentre";

    private final ServiceCentreService serviceCentreService=new ServiceCentreService();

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

    public Response createServiceCentre(Request request){
        ServiceCentre created=serviceCentreService.createServiceCentre(
                revertToJson(request.getBody(),ServiceCentre.class));
        remove(ALL_CENTRES);
        return responseBuilder(201,created);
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

    public Response getNearby(Request request){
        HashMap<String,String> parameters=extractParameters(request);
        return responseBuilder(200,serviceCentreService.findNearby(
                request.getUserId(),parameters.get("city"),parameters.get("state")));
    }
}