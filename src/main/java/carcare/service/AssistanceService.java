package CarCareBackend.src.main.java.carcare.service;
import CarCareBackend.src.main.java.carcare.model.Assistance;
import CarCareBackend.src.main.java.carcare.model.Mechanic;
import CarCareBackend.src.main.java.carcare.model.User;
import CarCareBackend.src.main.java.carcare.model.Vehicle;
import CarCareBackend.src.main.java.carcare.model.VehicleSummary;
import CarCareBackend.src.main.java.carcare.repository.AssistanceRepository;
import CarCareBackend.src.main.java.carcare.repository.MechanicRepository;
import CarCareBackend.src.main.java.carcare.repository.UserRepository;
import CarCareBackend.src.main.java.carcare.repository.VehicleRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
public class AssistanceService extends BaseService{
    private final AssistanceRepository assistanceRepository=new AssistanceRepository();
    private final MechanicRepository mechanicRepository=new MechanicRepository();
    private final VehicleRepository vehicleRepository=new VehicleRepository();
    private final UserRepository userRepository=new UserRepository();
    private static final Set<String> ASSISTANCE_TYPES=Set.of(
            "BREAKDOWN", "FLAT_TIRE", "BATTERY_FAILURE", "FUEL_DELIVERY",
            "ENGINE_FAILURE", "ACCIDENT", "TOWING", "OTHER"
    );
    private static final Set<String> STATUSES=Set.of(
            "REQUESTED", "ACCEPTED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS", "COMPLETED", "CANCELLED", "EXPIRED"
    );
    private static final Map<String, Set<String>> NEXT_STATUS=Map.of(
            "REQUESTED", Set.of("CANCELLED"),
            "ACCEPTED", Set.of("ON_THE_WAY", "CANCELLED"),
            "ON_THE_WAY", Set.of("ARRIVED", "IN_PROGRESS", "CANCELLED"),
            "ARRIVED", Set.of("COMPLETED", "CANCELLED"),
            "IN_PROGRESS", Set.of("COMPLETED", "CANCELLED")
    );
    private static final Set<String> USER_FIELDS=Set.of("assistanceType", "description", "address");
    private static final Set<String> ADMIN_FIELDS=Set.of("status", "estimatedCost", "finalCost");
    public record AssignedMechanic(UUID id, String name, String phoneNumber){}
    public record AssistanceDetails(Assistance request, AssignedMechanic mechanic, String message){}
    private AssistanceDetails details(Assistance assistance){
        AssignedMechanic assigned=null;
        if(assistance.getMechanicId()!=null){
            Mechanic mechanic=mechanicRepository.getMechanic(assistance.getMechanicId());
            if(mechanic!=null){
                assigned=new AssignedMechanic(mechanic.getId(), mechanic.getName(), mechanic.getPhoneNumber());
            }
        }
        String place=assistance.getCity()+", "+assistance.getState();
        String message=switch(assistance.getStatus()){
            case "REQUESTED"->mechanicRepository.countInCity(assistance.getCity(), assistance.getState())==0
                    ? "There are no mechanics registered in "+place+", so nobody can help yet."
                    : "Your request is visible to the mechanics in "+place+". Waiting for one to accept it.";
            case "ACCEPTED"->"A mechanic accepted your request";
            case "ON_THE_WAY"->"Your mechanic is on the way";
            case "ARRIVED"->"Your mechanic has arrived. Mark the request as completed once the problem is fixed";
            case "IN_PROGRESS"->"Your mechanic is working on it";
            case "COMPLETED"->"Assistance completed";
            case "CANCELLED"->"Request cancelled";
            case "EXPIRED"->"Nobody accepted your request in time. You can request help again or ask the community for help.";
            default->"";
        };
        return new AssistanceDetails(assistance, assigned, message);
    }
    public void validateAssistance(Assistance assistance){
        require(assistance.getUserId(), "User ID is required");
        require(assistance.getVehicleId(), "Vehicle ID is required");
        if(userRepository.getUser(assistance.getUserId())==null){
            throw new IllegalArgumentException("User does not exist");
        }
        Vehicle vehicle=vehicleRepository.getVehicle(assistance.getVehicleId());
        if(vehicle==null){
            throw new IllegalArgumentException("Vehicle does not exist");
        }
        if(!vehicle.getOwnerId().equals(assistance.getUserId())){
            throw new IllegalArgumentException("Vehicle does not belong to this user");
        }
        String type=requireString(assistance.getAssistanceType(), "Assistance type").toUpperCase(Locale.ROOT);
        if(!ASSISTANCE_TYPES.contains(type)){
            throw new IllegalArgumentException("Invalid assistance type");
        }
        assistance.setAssistanceType(type);
        String status=requireString(assistance.getStatus(), "Status").toUpperCase(Locale.ROOT);
        if(!STATUSES.contains(status)){
            throw new IllegalArgumentException("Invalid assistance status");
        }
        assistance.setStatus(status);
        assistance.setDescription(requireText(assistance.getDescription(), "Description"));
        assistance.setAddress(requireString(assistance.getAddress(), "Address"));
        assistance.setCity(requireString(assistance.getCity(), "City"));
        assistance.setState(requireString(assistance.getState(), "State"));
        requireNonNegative(assistance.getEstimatedCost(), "Estimated cost");
        requireNonNegative(assistance.getFinalCost(), "Final cost");
    }
    private Assistance owned(UUID id, UUID userId){
        Assistance assistance=found(assistanceRepository.getAssistanceRequest(id), "Assistance request not found");
        requireOwner(assistance.getUserId(), userId);
        return assistance;
    }
    public List<Assistance> getAssistanceRequests(UUID userId){
        return assistanceRepository.getAssistanceRequestsByUser(userId);
    }
    public AssistanceDetails getAssistanceDetails(UUID id, UUID userId){
        return details(owned(id, userId));
    }
    public AssistanceDetails createAssistanceRequest(Assistance assistance, UUID userId){
        for(Assistance existing:getAssistanceRequests(userId)){
            String status=existing.getStatus();
            if(!status.equals("COMPLETED")&&!status.equals("CANCELLED")&&!status.equals("EXPIRED")){
                throw new IllegalStateException("You already have a current request. Cancel it or mark it completed before asking again");
            }
        }
        LocalDateTime now=LocalDateTime.now();
        assistance.setId(UUID.randomUUID());
        assistance.setUserId(userId);
        assistance.setStatus("REQUESTED");
        assistance.setMechanicId(null);
        assistance.setAcceptedAt(null);
        assistance.setCompletedAt(null);
        assistance.setEstimatedCost(0);
        assistance.setFinalCost(0);
        assistance.setRequestedAt(now);
        assistance.setCreatedAt(now);
        assistance.setUpdatedAt(now);
        User user=userRepository.getUser(userId);
        if(user==null){
            throw new IllegalArgumentException("User does not exist");
        }
        if(assistance.getCity()==null||assistance.getCity().isBlank()){
            assistance.setCity(user.getCity());
        }
        if(assistance.getState()==null||assistance.getState().isBlank()){
            assistance.setState(user.getState());
        }
        validateAssistance(assistance);
        assistanceRepository.createAssistanceRequest(assistance);
        return details(assistance);
    }
    public record MechanicJobView(Assistance request, VehicleSummary vehicle, String customerName, String customerPhone){}
    public record MechanicDashboard(List<MechanicJobView> open, List<MechanicJobView> mine, String message){}
    private Mechanic mechanicOf(UUID userId){
        return found(mechanicRepository.getMechanicByUserId(userId), "No mechanic profile is linked to this account");
    }
    private MechanicJobView jobView(Assistance assistance, boolean withCustomer){
        VehicleSummary vehicle=VehicleSummary.of(vehicleRepository.getVehicle(assistance.getVehicleId()));
        User customer=withCustomer?userRepository.getUser(assistance.getUserId()):null;
        return new MechanicJobView(assistance, vehicle,
                customer==null?null:customer.getName(), customer==null?null:customer.getPhoneNumber());
    }
    public int countOpenForMechanic(UUID userId){
        Mechanic mechanic=mechanicOf(userId);
        return assistanceRepository.getOpenInArea(mechanic.getCity(),mechanic.getState()).size();
    }
    public MechanicDashboard mechanicDashboard(UUID userId){
        Mechanic mechanic=mechanicOf(userId);
        List<MechanicJobView> open=new ArrayList<>();
        for(Assistance assistance:assistanceRepository.getOpenInArea(mechanic.getCity(), mechanic.getState())){
            open.add(jobView(assistance, false));
        }
        List<MechanicJobView> mine=new ArrayList<>();
        for(Assistance assistance:assistanceRepository.getActiveByMechanic(mechanic.getId())){
            mine.add(jobView(assistance, true));
        }
        String message=open.isEmpty()
                ? "No requests are waiting in "+mechanic.getCity()+", "+mechanic.getState()+" right now."
                : open.size()+" request(s) waiting in "+mechanic.getCity()+", "+mechanic.getState()+".";
        return new MechanicDashboard(open, mine, message);
    }
    public MechanicJobView acceptAsMechanic(UUID requestId, UUID userId){
        Mechanic mechanic=mechanicOf(userId);
        Assistance assistance=found(assistanceRepository.getAssistanceRequest(requestId), "Assistance request not found");
        if(!assistance.getStatus().equals("REQUESTED")){
            throw notOpen(assistance, mechanic);
        }
        if(!mechanic.getCity().equalsIgnoreCase(assistance.getCity())||!mechanic.getState().equalsIgnoreCase(assistance.getState())){
            throw new SecurityException("This request is outside your area");
        }
        if(!mechanic.isAvailable()||!mechanic.isAcceptingRequests()){
            throw new IllegalStateException("You are switched off. Turn on your availability to accept requests");
        }
        if(!assistanceRepository.getActiveByMechanic(mechanic.getId()).isEmpty()){
            throw new IllegalStateException("Finish your current job before accepting another one");
        }
        LocalDateTime now=LocalDateTime.now();
        if(!assistanceRepository.claimAssistanceRequest(requestId, mechanic.getId(), now)){throw notOpen(assistanceRepository.getAssistanceRequest(requestId), mechanic);
        }
        mechanicRepository.setBusyUntil(mechanic.getId(), now.plusHours(12));      // held until the job is completed or cancelled
        return jobView(assistanceRepository.getAssistanceRequest(requestId), true);
    }
    public MechanicJobView mechanicStep(UUID requestId, UUID userId, String from, String to){
        Mechanic mechanic=mechanicOf(userId);
        Assistance assistance=found(assistanceRepository.getAssistanceRequest(requestId), "Assistance request not found");
        if(!mechanic.getId().equals(assistance.getMechanicId())){
            throw new SecurityException("This is not your job");
        }
        if(!assistance.getStatus().equals(from)){
            throw new IllegalStateException("This job is "+assistance.getStatus()+", so you cannot mark it as "+to);
        }
        assistance.setStatus(to);
        assistance.setUpdatedAt(LocalDateTime.now());
        assistanceRepository.replaceAssistanceRequest(requestId, assistance);
        return jobView(assistance, true);
    }
    private IllegalStateException notOpen(Assistance assistance, Mechanic mechanic){
        if(mechanic.getId().equals(assistance.getMechanicId())){
            return new IllegalStateException("You have already accepted this request");
        }
        if(assistance.getMechanicId()!=null){
            return new IllegalStateException("This request has already been accepted by another mechanic");
        }
        return new IllegalStateException("This request is "+assistance.getStatus()+" and can no longer be accepted");
    }
    private void releaseMechanic(Assistance assistance){
        UUID mechanicId=assistance.getMechanicId();
        if(mechanicId!=null&&assistanceRepository.getActiveForMechanic(mechanicId, assistance.getId()).isEmpty()){
            mechanicRepository.markFree(mechanicId);
        }
    }
    public AssistanceDetails replaceAssistanceRequest(UUID id, Assistance assistance, UUID userId){
        Assistance existing=owned(id, userId);
        checkNotClosed(existing);
        existing.setVehicleId(assistance.getVehicleId());
        existing.setAssistanceType(assistance.getAssistanceType());
        existing.setDescription(assistance.getDescription());
        existing.setAddress(assistance.getAddress());
        existing.setUpdatedAt(LocalDateTime.now());
        validateAssistance(existing);
        assistanceRepository.replaceAssistanceRequest(id, existing);
        return details(existing);
    }
    public AssistanceDetails updateAssistanceRequest(UUID id, String body, UUID userId){
        Assistance existing=owned(id, userId);
        checkNotClosed(existing);
        Assistance updated=patch(existing, body, USER_FIELDS);
        updated.setUpdatedAt(LocalDateTime.now());
        validateAssistance(updated);
        assistanceRepository.replaceAssistanceRequest(id, updated);
        return details(updated);
    }
    public AssistanceDetails cancelAssistanceRequest(UUID id, UUID userId){
        Assistance existing=owned(id, userId);
        checkNotClosed(existing);
        existing.setStatus("CANCELLED");
        existing.setUpdatedAt(LocalDateTime.now());
        assistanceRepository.replaceAssistanceRequest(id, existing);
        releaseMechanic(existing);
        return details(existing);
    }
    public AssistanceDetails completeAssistanceRequest(UUID id, UUID userId){
        Assistance existing=owned(id, userId);
        checkNotClosed(existing);
        String status=existing.getStatus();
        if(!status.equals("ARRIVED")&&!status.equals("IN_PROGRESS")){
            throw new IllegalStateException("Your mechanic has not arrived yet, so this request cannot be completed. Cancel it instead if you no longer need help.");
        }
        LocalDateTime now=LocalDateTime.now();
        existing.setStatus("COMPLETED");
        existing.setCompletedAt(now);
        existing.setUpdatedAt(now);
        assistanceRepository.replaceAssistanceRequest(id, existing);
        releaseMechanic(existing);
        return details(existing);
    }
    public List<Assistance> expireStale(){
        LocalDateTime cutoff=LocalDateTime.now().minusSeconds(AssistanceRepository.EXPIRY_SECONDS);
        List<Assistance> stale=assistanceRepository.getStale(cutoff);
        if(!stale.isEmpty()){
            assistanceRepository.expire(cutoff);
        }
        return stale;
    }
    public List<Assistance> getAllRequests(){
        return assistanceRepository.getAllAssistanceRequests();
    }

    public AssistanceDetails adminUpdate(UUID id, String body){
        Assistance existing=found(assistanceRepository.getAssistanceRequest(id), "Assistance request not found");
        checkNotClosed(existing);
        String oldStatus=existing.getStatus();
        Assistance updated=patch(existing, body, ADMIN_FIELDS);
        validateAssistance(updated);
        String newStatus=updated.getStatus();
        if(!newStatus.equals(oldStatus)&&!NEXT_STATUS.getOrDefault(oldStatus, Set.of()).contains(newStatus)){
            throw new IllegalStateException("A request cannot go from "+oldStatus+" to "+newStatus);
        }
        if(updated.getFinalCost()>0&&!newStatus.equals("IN_PROGRESS")&&!newStatus.equals("COMPLETED")){
            throw new IllegalStateException("The final cost can only be set once the work has started");
        }
        if(newStatus.equals("COMPLETED")){
            updated.setCompletedAt(LocalDateTime.now());
        }
        updated.setUpdatedAt(LocalDateTime.now());
        assistanceRepository.replaceAssistanceRequest(id, updated);
        if(newStatus.equals("COMPLETED")||newStatus.equals("CANCELLED")){
            releaseMechanic(updated);
        }
        return details(updated);
    }

    public AssignedMechanic getMechanic(UUID id, UUID userId){
        Assistance assistance=owned(id, userId);
        if(assistance.getMechanicId()==null){
            throw new IllegalStateException("No mechanic has accepted this request yet");
        }
        Mechanic mechanic=found(mechanicRepository.getMechanic(assistance.getMechanicId()), "Mechanic not found");
        return new AssignedMechanic(mechanic.getId(), mechanic.getName(), mechanic.getPhoneNumber());
    }
    private void checkNotClosed(Assistance assistance){
        if(assistance.getStatus().equals("COMPLETED")||assistance.getStatus().equals("CANCELLED")||assistance.getStatus().equals("EXPIRED")){
            throw new IllegalStateException("This request is "+assistance.getStatus()+" and cannot be changed");
        }
    }
}