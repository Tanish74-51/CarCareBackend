package CarCareBackend.src.main.java.carcare.service;
import CarCareBackend.src.main.java.carcare.model.Mechanic;
import CarCareBackend.src.main.java.carcare.model.ServiceCentre;
import CarCareBackend.src.main.java.carcare.model.ServiceVisit;
import CarCareBackend.src.main.java.carcare.model.User;
import CarCareBackend.src.main.java.carcare.model.Vehicle;
import CarCareBackend.src.main.java.carcare.model.VehicleSummary;
import CarCareBackend.src.main.java.carcare.repository.MechanicRepository;
import CarCareBackend.src.main.java.carcare.repository.ServiceCentreRepository;
import CarCareBackend.src.main.java.carcare.repository.ServiceVisitRepository;
import CarCareBackend.src.main.java.carcare.repository.UserRepository;
import CarCareBackend.src.main.java.carcare.repository.VehicleRepository;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
public class ServiceVisitService extends BaseService{
    private final ServiceVisitRepository serviceVisitRepository=new ServiceVisitRepository();
    private final VehicleRepository vehicleRepository=new VehicleRepository();
    private final ServiceCentreRepository serviceCentreRepository=new ServiceCentreRepository();
    private final MechanicRepository mechanicRepository=new MechanicRepository();
    private final UserRepository userRepository=new UserRepository();
    private static final Set<String> STATUSES=Set.of(
            "REQUESTED", "SCHEDULED", "ARRIVED", "IN_PROGRESS", "WORK_DONE", "COMPLETED", "CANCELLED"
    );
    private static final Map<String, Set<String>> NEXT_STATUS=Map.of(
            "REQUESTED", Set.of("CANCELLED"),                  // accepting goes through assignMechanic()
            "SCHEDULED", Set.of("ARRIVED", "CANCELLED"),
            "ARRIVED", Set.of("IN_PROGRESS", "CANCELLED"),
            "IN_PROGRESS", Set.of("COMPLETED", "CANCELLED"),
            "WORK_DONE", Set.of("COMPLETED", "CANCELLED")      // the mechanic sets WORK_DONE through markWorkDone()
    );
    private static final Set<String> USER_FIELDS=Set.of(
            "serviceCentreId", "serviceType", "description", "status", "scheduledAt", "notes"
    );
    private static final Set<String> ADMIN_FIELDS=Set.of("status", "cost", "notes");
    public record AssignedMechanic(UUID id, String name, String phoneNumber){}
    public record VisitDetails(ServiceVisit visit, ServiceCentre serviceCentre, AssignedMechanic mechanic){}
    public record Customer(UUID id, String name, String phoneNumber){}
    public record CentreVisit(ServiceVisit visit, VehicleSummary vehicle, Customer customer, AssignedMechanic mechanic){}
    private VisitDetails details(ServiceVisit visit){
        ServiceCentre centre=serviceCentreRepository.getServiceCentre(visit.getServiceCentreId());
        AssignedMechanic assigned=null;
        if(visit.getMechanicId()!=null){
            Mechanic mechanic=mechanicRepository.getMechanic(visit.getMechanicId());
            if(mechanic!=null){
                assigned=new AssignedMechanic(mechanic.getId(), mechanic.getName(), mechanic.getPhoneNumber());
            }
        }
        return new VisitDetails(visit, centre, assigned);
    }
    public void validateServiceVisit(ServiceVisit visit){
        require(visit.getVehicleId(), "Vehicle ID is required");
        require(visit.getServiceCentreId(), "Service centre ID is required");
        if(vehicleRepository.getVehicle(visit.getVehicleId())==null){
            throw new IllegalArgumentException("Vehicle does not exist");
        }
        if(serviceCentreRepository.getServiceCentre(visit.getServiceCentreId())==null){
            throw new IllegalArgumentException("Service centre does not exist");
        }
        if(visit.getMechanicId()!=null &&
                mechanicRepository.getMechanic(visit.getMechanicId())==null){
            throw new IllegalArgumentException("Mechanic does not exist");
        }
        visit.setServiceType(requireString(visit.getServiceType(), "Service type"));
        visit.setDescription(optionalText(visit.getDescription(), "Description"));
        visit.setNotes(optionalText(visit.getNotes(), "Notes"));
        String status=requireString(visit.getStatus(), "Status").toUpperCase(Locale.ROOT);
        if(!STATUSES.contains(status)){
            throw new IllegalArgumentException("Invalid service visit status");
        }
        visit.setStatus(status);
        require(visit.getScheduledAt(), "Scheduled date is required");
        requireNonNegative(visit.getCost(), "Cost");
    }
    private void checkSchedule(ServiceVisit visit, ServiceCentre centre){
        LocalDateTime at=visit.getScheduledAt();
        if(at.isBefore(LocalDateTime.now().minusMinutes(5))){
            throw new IllegalArgumentException("That date and time is in the past");
        }
        LocalTime open;
        LocalTime close;
        try{
            open=LocalTime.parse(centre.getOpeningTime());
            close=LocalTime.parse(centre.getClosingTime());
        }catch(DateTimeParseException|NullPointerException e){
            return;
        }
        LocalTime time=at.toLocalTime();
        boolean isOpen=open.isBefore(close)
                ? !time.isBefore(open)&&time.isBefore(close)
                : !time.isBefore(open)||time.isBefore(close);
        if(!isOpen){
            throw new IllegalArgumentException(centre.getName()+" is open "+open+"-"+close
                    + ". Pick a time within those hours.");
        }
    }
    private void requireOwnVehicle(UUID vehicleId, UUID userId){
        Vehicle vehicle=vehicleRepository.getVehicle(require(vehicleId, "Vehicle ID is required"));
        if(vehicle==null){
            throw new IllegalArgumentException("Vehicle does not exist");
        }
        requireOwner(vehicle.getOwnerId(), userId);
    }
    private ServiceVisit owned(UUID id, UUID userId){
        ServiceVisit visit=found(serviceVisitRepository.getServiceVisit(id), "Service visit not found");
        requireOwnVehicle(visit.getVehicleId(), userId);
        return visit;
    }
    private void requireTakingBookings(UUID centreId){
        ServiceCentre centre=found(serviceCentreRepository.getServiceCentre(centreId),"Service centre not found");
        if(!centre.isVerified()){
            throw new IllegalStateException(centre.getName()+" has not been verified yet");
        }
        if(!centre.isAcceptingVehicles()){
            throw new IllegalStateException(centre.getName()+" is not accepting vehicles right now");
        }
    }
    public CentreVisit assignMechanic(UUID id,UUID centreUserId,UUID mechanicId){
        ServiceCentre centre=centreOf(centreUserId);
        ServiceVisit visit=found(serviceVisitRepository.getServiceVisit(id),"Service visit not found");
        if(!visit.getServiceCentreId().equals(centre.getId())){
            throw new SecurityException("This booking belongs to another service centre");
        }
        if(!visit.getStatus().equals("REQUESTED")){
            throw new IllegalStateException("This booking is not waiting to be accepted");
        }
        Mechanic mechanic=found(mechanicRepository.getMechanic(require(mechanicId,"Mechanic ID is required")),"Mechanic not found");
        if(!centre.getId().equals(mechanic.getServiceCentreId())){
            throw new SecurityException("That mechanic does not work at your centre");
        }
        visit.setMechanicId(mechanic.getId());
        visit.setStatus("SCHEDULED");
        visit.setUpdatedAt(LocalDateTime.now());
        serviceVisitRepository.replaceServiceVisit(id,visit);
        return centreVisit(visit);
    }
    public CentreVisit markWorkDone(UUID id,UUID userId){
        Mechanic mechanic=found(mechanicRepository.getMechanicByUserId(userId),"No mechanic profile is linked to this account");
        ServiceVisit visit=found(serviceVisitRepository.getServiceVisit(id),"Service visit not found");
        if(!mechanic.getId().equals(visit.getMechanicId())){
            throw new SecurityException("This is not your job");
        }
        if(!visit.getStatus().equals("IN_PROGRESS")){
            throw new IllegalStateException("This job is "+visit.getStatus()+", so it cannot be marked as work done. The centre has to start the work first.");
        }
        visit.setStatus("WORK_DONE");
        visit.setUpdatedAt(LocalDateTime.now());
        serviceVisitRepository.replaceServiceVisit(id,visit);
        return centreVisit(visit);
    }
    public List<CentreVisit> getMechanicVisits(UUID userId){
        Mechanic mechanic=found(mechanicRepository.getMechanicByUserId(userId),"No mechanic profile is linked to this account");
        List<CentreVisit> result=new ArrayList<>();
        if(mechanic.getServiceCentreId()==null){
            return result;
        }
        for(ServiceVisit visit:serviceVisitRepository.getServiceVisitsByCentre(mechanic.getServiceCentreId())){
            if(mechanic.getId().equals(visit.getMechanicId())){
                result.add(centreVisit(visit));
            }
        }
        return result;
    }
    public List<VisitDetails> getServiceVisits(UUID userId){
        List<VisitDetails> result=new ArrayList<>();
        for(ServiceVisit visit:serviceVisitRepository.getServiceVisitsByUser(userId)){
            result.add(details(visit));
        }
        return result;
    }
    public VisitDetails getServiceVisitDetails(UUID id, UUID userId){
        return details(owned(id, userId));
    }
    public VisitDetails createServiceVisit(ServiceVisit visit, UUID userId){
        LocalDateTime now=LocalDateTime.now();
        visit.setId(UUID.randomUUID());
        visit.setStatus("REQUESTED");
        visit.setMechanicId(null);
        visit.setCompletedAt(null);
        visit.setCost(0);
        visit.setCreatedAt(now);
        visit.setUpdatedAt(now);
        if(visit.getScheduledAt()==null){
            visit.setScheduledAt(now);
        }
        requireOwnVehicle(visit.getVehicleId(), userId);
        validateServiceVisit(visit);                       // everything that can be wrong is checked BEFORE a mechanic is held
        checkSchedule(visit, serviceCentreRepository.getServiceCentre(visit.getServiceCentreId()));
        requireTakingBookings(visit.getServiceCentreId());
        serviceVisitRepository.createServiceVisit(visit);
        return details(visit);
    }
    public VisitDetails replaceServiceVisit(UUID id, ServiceVisit visit, UUID userId){
        ServiceVisit existing=owned(id, userId);
        checkNotClosed(existing);
        UUID oldCentre=existing.getServiceCentreId();
        LocalDateTime oldTime=existing.getScheduledAt();
        existing.setServiceCentreId(visit.getServiceCentreId());
        existing.setServiceType(visit.getServiceType());
        existing.setDescription(visit.getDescription());
        existing.setScheduledAt(visit.getScheduledAt());
        existing.setNotes(visit.getNotes());
        existing.setUpdatedAt(LocalDateTime.now());
        validateServiceVisit(existing);
        return saveChanged(id, existing, oldCentre, oldTime);
    }
    public VisitDetails updateServiceVisit(UUID id, String body, UUID userId){
        ServiceVisit existing=owned(id, userId);
        checkNotClosed(existing);
        UUID oldCentre=existing.getServiceCentreId();     // patch() changes "existing" in place
        LocalDateTime oldTime=existing.getScheduledAt();
        String oldStatus=existing.getStatus();
        ServiceVisit updated=patch(existing, body, USER_FIELDS);
        updated.setUpdatedAt(LocalDateTime.now());
        validateServiceVisit(updated);
        if(!updated.getStatus().equals(oldStatus)){
            if(!updated.getStatus().equals("CANCELLED")||!(oldStatus.equals("REQUESTED")||oldStatus.equals("SCHEDULED"))){
                throw new IllegalStateException("You can only cancel a booking that has not started yet");
            }
        }
        return saveChanged(id, updated, oldCentre, oldTime);
    }
    private VisitDetails saveChanged(UUID id, ServiceVisit visit, UUID oldCentre, LocalDateTime oldTime){
        boolean centreChanged=!Objects.equals(oldCentre, visit.getServiceCentreId());
        boolean timeChanged=!Objects.equals(oldTime, visit.getScheduledAt());
        if((centreChanged||timeChanged)&&!visit.getStatus().equals("CANCELLED")){
            checkSchedule(visit, serviceCentreRepository.getServiceCentre(visit.getServiceCentreId()));
        }
        if(centreChanged&&!visit.getStatus().equals("CANCELLED")){
            requireTakingBookings(visit.getServiceCentreId());
            visit.setMechanicId(null);
            visit.setStatus("REQUESTED");              // the new centre has to accept it
        }
        serviceVisitRepository.replaceServiceVisit(id, visit);
        return details(visit);
    }
    public void deleteServiceVisit(UUID id, UUID userId){
        owned(id, userId);
        serviceVisitRepository.deleteServiceVisit(id);
    }
    public List<VisitDetails> getAllServiceVisits(){
        List<VisitDetails> result=new ArrayList<>();
        for(ServiceVisit visit:serviceVisitRepository.getAllServiceVisits()){
            result.add(details(visit));
        }
        return result;
    }
    public VisitDetails adminUpdate(UUID id, String body){
        ServiceVisit existing=found(serviceVisitRepository.getServiceVisit(id), "Service visit not found");
        return details(staffUpdate(id, existing, body));
    }
    private ServiceVisit staffUpdate(UUID id, ServiceVisit existing, String body){
        checkNotClosed(existing);
        String oldStatus=existing.getStatus();
        ServiceVisit updated=patch(existing, body, ADMIN_FIELDS);
        updated.setUpdatedAt(LocalDateTime.now());
        validateServiceVisit(updated);
        String newStatus=updated.getStatus();
        if(!newStatus.equals(oldStatus)&&!NEXT_STATUS.getOrDefault(oldStatus, Set.of()).contains(newStatus)){
            throw new IllegalStateException("A booking cannot go from "+oldStatus+" to "+newStatus);
        }
        if(updated.getCost()>0&&!newStatus.equals("IN_PROGRESS")&&!newStatus.equals("COMPLETED")){
            throw new IllegalStateException("The cost can only be set once the work has started");
        }
        if(newStatus.equals("COMPLETED")){
            updated.setCompletedAt(LocalDateTime.now());
        }
        serviceVisitRepository.replaceServiceVisit(id, updated);
        return updated;
    }
    private CentreVisit centreVisit(ServiceVisit visit){
        Vehicle vehicle=vehicleRepository.getVehicle(visit.getVehicleId());
        User owner=vehicle==null?null:userRepository.getUser(vehicle.getOwnerId());
        AssignedMechanic assigned=null;
        if(visit.getMechanicId()!=null){
            Mechanic mechanic=mechanicRepository.getMechanic(visit.getMechanicId());
            if(mechanic!=null){
                assigned=new AssignedMechanic(mechanic.getId(), mechanic.getName(), mechanic.getPhoneNumber());
            }
        }
        return new CentreVisit(visit, VehicleSummary.of(vehicle),
                owner==null?null:new Customer(owner.getId(), owner.getName(), owner.getPhoneNumber()), assigned);
    }
    private ServiceCentre centreOf(UUID centreUserId){
        return found(serviceCentreRepository.getServiceCentreByOwner(centreUserId), "No service centre is linked to this account");
    }
    public List<CentreVisit> getCentreVisits(UUID centreUserId){
        List<CentreVisit> result=new ArrayList<>();
        for(ServiceVisit visit:serviceVisitRepository.getServiceVisitsByCentre(centreOf(centreUserId).getId())){
            result.add(centreVisit(visit));
        }
        return result;
    }

    public CentreVisit centreUpdate(UUID id, UUID centreUserId, String body){
        ServiceCentre centre=centreOf(centreUserId);
        ServiceVisit existing=found(serviceVisitRepository.getServiceVisit(id), "Service visit not found");
        if(!existing.getServiceCentreId().equals(centre.getId())){
            throw new SecurityException("This booking belongs to another service centre");
        }
        return centreVisit(staffUpdate(id, existing, body));
    }
    private void checkNotClosed(ServiceVisit visit){
        if(visit.getStatus().equals("COMPLETED")||visit.getStatus().equals("CANCELLED")){
            throw new IllegalStateException("This service visit is "+visit.getStatus()+" and cannot be changed");
        }
    }
}