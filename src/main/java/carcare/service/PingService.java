package CarCareBackend.src.main.java.carcare.service;
import CarCareBackend.src.main.java.carcare.model.Ping;
import CarCareBackend.src.main.java.carcare.model.User;
import CarCareBackend.src.main.java.carcare.model.Vehicle;
import CarCareBackend.src.main.java.carcare.model.VehicleSummary;
import CarCareBackend.src.main.java.carcare.repository.PingRepository;
import CarCareBackend.src.main.java.carcare.repository.UserRepository;
import CarCareBackend.src.main.java.carcare.repository.VehicleRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
public class PingService extends BaseService{
    private final PingRepository pingRepository=new PingRepository();
    private final UserRepository userRepository=new UserRepository();
    private final VehicleRepository vehicleRepository=new VehicleRepository();
    private static final String ACTIVE="ACTIVE";
    private static final String ACCEPTED="ACCEPTED";
    private static final String ON_THE_WAY="ON_THE_WAY";
    private static final String ARRIVED="ARRIVED";
    private static final String EXPIRED="EXPIRED";
    private static final String COMPLETED="COMPLETED";
    private static final String CANCELLED="CANCELLED";
    private static final Set<String> EDITABLE_FIELDS=Set.of("title", "description", "address");
    public record Helper(UUID id, String name, String phoneNumber){}
    public record Requester(UUID id, String name, String phoneNumber){}
    public record PingDetails(Ping ping, Helper helper, Requester requester, String message){}
    public record OpenPing(Ping ping, VehicleSummary vehicle, String requesterName){}
    private PingDetails details(Ping ping, UUID viewerId){
        boolean isOwner=viewerId.equals(ping.getUserId());
        String place=ping.getCity()+", "+ping.getState();
        Helper helper=null;
        if(isOwner&&ping.getAcceptedBy()!=null){
            User user=userRepository.getUser(ping.getAcceptedBy());
            if(user!=null){
                helper=new Helper(user.getId(), user.getName(), user.getPhoneNumber());
            }
        }
        Requester requester=null;
        if(!isOwner&&viewerId.equals(ping.getAcceptedBy())){
            User asker=userRepository.getUser(ping.getUserId());
            if(asker!=null){
                requester=new Requester(asker.getId(), asker.getName(), asker.getPhoneNumber());
            }
        }
        String message=switch(ping.getStatus()){
            case ACTIVE->userRepository.countOthersInCityAndState(ping.getCity(), ping.getState(), ping.getUserId())==0
                    ? "There is no other user registered in "+place+", so nobody can help yet."
                    : "Your ping is visible to the other users in "+place+". Waiting for someone to accept it.";
            case ACCEPTED->isOwner?"A helper has accepted your ping":"You are helping with this ping";
            case ON_THE_WAY->isOwner?"Your helper is on the way":"You are on your way";
            case ARRIVED->isOwner?"Your helper has arrived. Mark the ping as completed once the problem is fixed":"You have arrived. The ping will be marked completed once the problem is fixed";
            case EXPIRED->"Nobody accepted this ping in time. You can ask again.";
            case COMPLETED->"Ping completed";
            case CANCELLED->"Ping cancelled";
            default->"";
        };
        return new PingDetails(ping, helper, requester, message);
    }
    public void validatePing(Ping ping){
        require(ping.getUserId(), "User ID is required");
        require(ping.getVehicleId(), "Vehicle ID is required");
        if(userRepository.getUser(ping.getUserId())==null){
            throw new IllegalArgumentException("User does not exist");
        }
        Vehicle vehicle=vehicleRepository.getVehicle(ping.getVehicleId());
        if(vehicle==null){
            throw new IllegalArgumentException("Vehicle does not exist");
        }
        if(!vehicle.getOwnerId().equals(ping.getUserId())){
            throw new IllegalArgumentException("Vehicle does not belong to this user");
        }
        ping.setTitle(requireString(ping.getTitle(), "Title"));
        ping.setDescription(requireText(ping.getDescription(), "Description"));
        ping.setAddress(requireString(ping.getAddress(), "Address"));
        ping.setCity(requireString(ping.getCity(), "City"));
        ping.setState(requireString(ping.getState(), "State"));
    }
    public List<Ping> getPings(UUID userId){
        return pingRepository.getPingsForUser(userId);
    }
    public Ping getPing(UUID id, UUID userId){
        Ping ping=found(pingRepository.getPing(id), "Ping not found");
        if(!userId.equals(ping.getUserId())&&!userId.equals(ping.getAcceptedBy())){
            throw new SecurityException("This ping belongs to other users");
        }
        return ping;
    }
    public PingDetails getPingDetails(UUID id, UUID userId){
        return details(getPing(id, userId), userId);
    }
    // creates the ping. Nobody is picked: it stays ACTIVE until another user in the same city and state accepts it
    public PingDetails createPing(Ping ping, UUID userId){
        for(Ping existing:pingRepository.getPingsForUser(userId)){
            String status=existing.getStatus();
            if(userId.equals(existing.getUserId())&&!status.equals(COMPLETED)&&!status.equals(CANCELLED)&&!status.equals(EXPIRED)){
                throw new IllegalStateException("You already have a current ping. Cancel it or mark it completed before asking again");
            }
        }
        LocalDateTime now=LocalDateTime.now();
        ping.setId(UUID.randomUUID());
        ping.setUserId(userId);
        ping.setStatus(ACTIVE);
        ping.setAcceptedBy(null);
        ping.setAcceptedAt(null);
        ping.setCompletedAt(null);
        ping.setCreatedAt(now);
        ping.setUpdatedAt(now);
        User owner=userRepository.getUser(userId);
        if(owner==null){
            throw new IllegalArgumentException("User does not exist");
        }
        if(ping.getCity()==null||ping.getCity().isBlank()){
            ping.setCity(owner.getCity());
        }
        if(ping.getState()==null||ping.getState().isBlank()){
            ping.setState(owner.getState());
        }
        validatePing(ping);
        pingRepository.createPing(ping);
        return details(ping, userId);
    }
    public int countOpenPings(UUID userId){
        User me=found(userRepository.getUser(userId),"User not found");
        return pingRepository.getOpenInArea(me.getCity(),me.getState(),userId).size();
    }
    public List<OpenPing> getOpenPings(UUID userId){
        User me=found(userRepository.getUser(userId), "User not found");
        List<OpenPing> result=new ArrayList<>();
        for(Ping ping:pingRepository.getOpenInArea(me.getCity(), me.getState(), userId)){
            User asker=userRepository.getUser(ping.getUserId());
            result.add(new OpenPing(ping, VehicleSummary.of(vehicleRepository.getVehicle(ping.getVehicleId())), asker==null?null:asker.getName()));
        }
        return result;
    }
    public PingDetails acceptPing(UUID id, UUID userId){
        Ping ping=found(pingRepository.getPing(id), "Ping not found");
        if(userId.equals(ping.getUserId())){
            throw new IllegalStateException("You cannot accept your own ping");
        }
        if(!ping.getStatus().equals(ACTIVE)){
            throw notOpen(ping, userId);
        }
        User me=found(userRepository.getUser(userId), "User not found");
        if(!me.getCity().equalsIgnoreCase(ping.getCity())||!me.getState().equalsIgnoreCase(ping.getState())){
            throw new SecurityException("This ping is outside your area");
        }
        if(!pingRepository.getActiveForHelper(userId, id).isEmpty()){
            throw new IllegalStateException("Finish the ping you are already helping with before accepting another one");
        }
        if(!pingRepository.claimPing(id, userId, LocalDateTime.now())){
            throw notOpen(pingRepository.getPing(id), userId);
        }
        return details(pingRepository.getPing(id), userId);
    }
    private IllegalStateException notOpen(Ping ping, UUID userId){
        if(userId.equals(ping.getAcceptedBy())){
            return new IllegalStateException("You have already accepted this ping");
        }
        if(ping.getAcceptedBy()!=null){
            return new IllegalStateException("This ping has already been accepted by someone else");
        }
        return new IllegalStateException("This ping is "+ping.getStatus()+" and can no longer be accepted");
    }
    public PingDetails helperStep(UUID id, UUID userId, String from, String to){
        Ping ping=found(pingRepository.getPing(id), "Ping not found");
        if(!userId.equals(ping.getAcceptedBy())){
            throw new SecurityException("You are not helping with this ping");
        }
        if(!ping.getStatus().equals(from)){
            throw new IllegalStateException("This ping is "+ping.getStatus()+", so you cannot mark it as "+to);
        }
        ping.setStatus(to);
        ping.setUpdatedAt(LocalDateTime.now());
        pingRepository.replacePing(id, ping);
        return details(ping, userId);
    }
    public List<Ping> expireStale(){
        LocalDateTime cutoff=LocalDateTime.now().minusSeconds(PingRepository.EXPIRY_SECONDS);
        List<Ping> stale=pingRepository.getStale(cutoff);
        if(!stale.isEmpty()){
            pingRepository.expire(cutoff);
        }
        return stale;
    }
    private void releaseHelper(Ping ping){
        UUID helperId=ping.getAcceptedBy();
        if(helperId!=null&&pingRepository.getActiveForHelper(helperId, ping.getId()).isEmpty()){
            userRepository.markFree(helperId);
        }
    }
    public PingDetails updatePing(UUID id, String json, UUID userId){
        Ping existing=getPing(id, userId);
        requireOwner(existing.getUserId(), userId);
        checkNotClosed(existing);
        Ping updated=patch(existing, json, EDITABLE_FIELDS);
        updated.setUpdatedAt(LocalDateTime.now());
        validatePing(updated);
        pingRepository.replacePing(id, updated);
        return details(updated, userId);
    }
    public PingDetails completePing(UUID id, UUID userId){
        Ping ping=getPing(id, userId);
        requireOwner(ping.getUserId(), userId);
        String status=ping.getStatus();
        if(status.equals(ACTIVE)){
            throw new IllegalStateException("Nobody has accepted this ping yet, so it cannot be completed. Cancel it instead.");
        }
        if(status.equals(ACCEPTED)||status.equals(ON_THE_WAY)){
            throw new IllegalStateException("Your helper has not arrived yet, so this ping cannot be completed. Cancel it instead if you no longer need help.");
        }
        if(!status.equals(ARRIVED)){
            throw new IllegalStateException("This ping is "+status+" and cannot be completed");
        }
        ping.setStatus(COMPLETED);
        ping.setCompletedAt(LocalDateTime.now());
        ping.setUpdatedAt(LocalDateTime.now());
        pingRepository.replacePing(id, ping);
        releaseHelper(ping);
        return details(ping, userId);
    }
    public PingDetails cancelPing(UUID id, UUID userId){
        Ping ping=getPing(id, userId);
        requireOwner(ping.getUserId(), userId);
        checkNotClosed(ping);
        ping.setStatus(CANCELLED);
        ping.setUpdatedAt(LocalDateTime.now());
        pingRepository.replacePing(id, ping);
        releaseHelper(ping);
        return details(ping, userId);
    }

    public Helper getHelper(UUID id, UUID userId){
        Ping ping=getPing(id, userId);
        requireOwner(ping.getUserId(), userId);
        if(ping.getAcceptedBy()==null){
            throw new IllegalStateException("No one has accepted this ping yet");
        }
        User helper=found(userRepository.getUser(ping.getAcceptedBy()), "Helper not found");
        return new Helper(helper.getId(), helper.getName(), helper.getPhoneNumber());
    }
    private void checkNotClosed(Ping ping){
        if(ping.getStatus().equals(COMPLETED)||ping.getStatus().equals(CANCELLED)||ping.getStatus().equals(EXPIRED)){
            throw new IllegalStateException("This ping is "+ping.getStatus()+" and cannot be changed");
        }
    }
}
