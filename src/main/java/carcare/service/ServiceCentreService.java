package CarCareBackend.src.main.java.carcare.service;
import CarCareBackend.src.main.java.carcare.model.Mechanic;
import CarCareBackend.src.main.java.carcare.model.ServiceCentre;
import CarCareBackend.src.main.java.carcare.repository.MechanicApplicationRepository;
import CarCareBackend.src.main.java.carcare.repository.MechanicRepository;
import CarCareBackend.src.main.java.carcare.repository.ServiceCentreRepository;
import CarCareBackend.src.main.java.carcare.model.User;
import CarCareBackend.src.main.java.carcare.repository.UserRepository;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
public class ServiceCentreService extends BaseService{
    private final ServiceCentreRepository serviceCentreRepository=new ServiceCentreRepository();
    private final UserRepository userRepository=new UserRepository();
    private final UserService userService=new UserService();
    private final MechanicRepository mechanicRepository=new MechanicRepository();
    private final MechanicApplicationRepository applicationRepository=new MechanicApplicationRepository();
    private static final DateTimeFormatter HH_MM=DateTimeFormatter.ofPattern("HH:mm");
    private static final Set<String> EDITABLE_FIELDS=Set.of(
            "name","phoneNumber","email","address","city","state","postalCode",
            "services","vehicleTypes","emergencyService","openingTime","closingTime",
            "acceptingVehicles"
    );
    public void validateServiceCentre(ServiceCentre centre){
        centre.setName(requireString(centre.getName(),"Name"));
        centre.setPhoneNumber(requirePhone(centre.getPhoneNumber()));
        centre.setEmail(requireEmail(centre.getEmail()));
        centre.setAddress(requireString(centre.getAddress(),"Address"));
        centre.setCity(requireString(centre.getCity(),"City"));
        centre.setState(requireString(centre.getState(),"State"));
        centre.setPostalCode(requireString(centre.getPostalCode(),"Postal code"));
        if(centre.getServices()==null||centre.getServices().isEmpty()){
            throw new IllegalArgumentException("At least one service is required");
        }
        if(centre.getVehicleTypes()==null||centre.getVehicleTypes().isEmpty()){
            throw new IllegalArgumentException("At least one vehicle type is required");
        }
        List<String> services=new ArrayList<>();
        for(String service:centre.getServices()){
            services.add(requireString(service,"Service"));
        }
        centre.setServices(services);
        List<String> vehicleTypes=new ArrayList<>();
        for(String type:centre.getVehicleTypes()){
            vehicleTypes.add(requireString(type,"Vehicle type"));
        }
        centre.setVehicleTypes(vehicleTypes);
        centre.setOpeningTime(parseTime(centre.getOpeningTime(),"Opening time"));
        centre.setClosingTime(parseTime(centre.getClosingTime(),"Closing time"));
    }
    private String parseTime(String value,String fieldName){
        String trimmed=requireString(value,fieldName);
        try{
            return LocalTime.parse(trimmed,HH_MM).format(HH_MM);
        }catch(DateTimeParseException e){
            throw new IllegalArgumentException(fieldName+" must use HH:mm format");
        }
    }
    public List<ServiceCentre> getAllServiceCentres(){
        return serviceCentreRepository.getAllServiceCentres();
    }
    public List<ServiceCentre> getServiceCentresByVerified(boolean verified){
        return serviceCentreRepository.getServiceCentresByVerified(verified);
    }
    public record VerificationStatus(UUID serviceCentreId,String name,boolean verified,String message){}
    public VerificationStatus getVerificationStatus(UUID ownerUserId){
        ServiceCentre centre=getCentreOfOwner(ownerUserId);
        String message=centre.isVerified()
                ?"Your service centre is verified. You have full access."
                :"Your service centre is waiting for an administrator to verify it.";
        return new VerificationStatus(centre.getId(),centre.getName(),centre.isVerified(),message);
    }
    public boolean isOwnerVerified(UUID ownerUserId){
        ServiceCentre centre=serviceCentreRepository.getServiceCentreByOwner(ownerUserId);
        return centre!=null&&centre.isVerified();
    }
    public ServiceCentre getServiceCentre(UUID id){
        return found(serviceCentreRepository.getServiceCentre(id),"Service centre not found");
    }
    public ServiceCentre verify(UUID id){
        ServiceCentre centre=getServiceCentre(id);
        if(centre.isVerified()){
            throw new IllegalStateException("This service centre is already verified");
        }
        LocalDateTime now=LocalDateTime.now();
        serviceCentreRepository.setVerified(id,true,now);
        centre.setVerified(true);
        centre.setUpdatedAt(now);
        return centre;
    }
    public ServiceCentre replaceServiceCentre(UUID id,ServiceCentre centre){
        ServiceCentre existing=getServiceCentre(id);
        centre.setId(id);
        centre.setVerified(existing.isVerified()); // approval only goes through verify()
        centre.setOwnerName(existing.getOwnerName());
        centre.setOwnerPhone(existing.getOwnerPhone());
        centre.setOwnerUserId(existing.getOwnerUserId());
        centre.setCreatedAt(existing.getCreatedAt());
        centre.setUpdatedAt(LocalDateTime.now());
        validateServiceCentre(centre);
        checkNotDuplicate(centre);
        serviceCentreRepository.replaceServiceCentre(id,centre);
        return centre;
    }
    public ServiceCentre updateServiceCentre(UUID id,String body){
        ServiceCentre updated=patch(getServiceCentre(id),body,EDITABLE_FIELDS);
        updated.setUpdatedAt(LocalDateTime.now());
        validateServiceCentre(updated);
        checkNotDuplicate(updated);
        serviceCentreRepository.replaceServiceCentre(id,updated);
        return updated;
    }
    public void deleteServiceCentre(UUID id){
        getServiceCentre(id);
        serviceCentreRepository.deleteServiceCentre(id);
    }
    public record Registration(ServiceCentre centre,String password){}
    public ServiceCentre register(Registration registration){
        ServiceCentre centre=require(registration.centre(),"Service centre details are required");
        String password=require(registration.password(),"Password is required");
        LocalDateTime now=LocalDateTime.now();
        centre.setId(UUID.randomUUID());
        centre.setVerified(false); // whatever the body says
        centre.setOwnerUserId(null);
        centre.setCreatedAt(now);
        centre.setUpdatedAt(now);
        validateServiceCentre(centre);
        centre.setOwnerName(requireString(centre.getOwnerName(),"Owner name"));
        centre.setOwnerPhone(requirePhone(centre.getOwnerPhone()));
        checkNotDuplicate(centre);
        // the login is the centre itself: centre email, centre phone, centre address
        User login=new User();
        login.setName(centre.getName());
        login.setEmail(centre.getEmail());
        login.setPhoneNumber(centre.getPhoneNumber());
        login.setAddress(centre.getAddress());
        login.setCity(centre.getCity());
        login.setState(centre.getState());
        login.setPassword(password);
        User created=userService.createUser(login,User.CENTRE); // validates the password and checks the email is free
        centre.setOwnerUserId(created.getId());
        try{
            serviceCentreRepository.createServiceCentre(centre);
        }catch(RuntimeException e){
            userRepository.deleteUser(created.getId()); // don't leave a login with no centre
            throw e;
        }
        return centre;
    }
    public ServiceCentre getCentreOfOwner(UUID ownerUserId){
        return found(serviceCentreRepository.getServiceCentreByOwner(ownerUserId),
                "No service centre is linked to this account");
    }
    public List<Mechanic> getMechanics(UUID ownerUserId){
        return mechanicRepository.getMechanicsByCentre(getCentreOfOwner(ownerUserId).getId());
    }
    public UUID removeMechanic(UUID mechanicId,UUID ownerUserId){
        ServiceCentre centre=getCentreOfOwner(ownerUserId);
        return applicationRepository.removeMechanic(mechanicId,centre.getId(),LocalDateTime.now());
    }
    public record NearbyCentres(String city,String state,List<ServiceCentre> serviceCentres,String message){}
    public NearbyCentres findNearby(UUID userId,String city,String state){
        User user=found(userRepository.getUser(userId),"User not found");
        String cleanCity=requireString(city==null||city.isBlank()?user.getCity():city,"City");
        String cleanState=requireString(state==null||state.isBlank()?user.getState():state,"State");
        List<ServiceCentre> centres=serviceCentreRepository.getServiceCentresByCityAndState(cleanCity,cleanState);
        String message=centres.isEmpty()
                ?"There are no service centres in "+cleanCity+", "+cleanState+"."
                :"Found "+centres.size()+" service centre"+(centres.size()==1?"":"s")+" in "+cleanCity+", "+cleanState+".";
        return new NearbyCentres(cleanCity,cleanState,centres,message);
    }
    private void checkNotDuplicate(ServiceCentre centre){
        ServiceCentre same=serviceCentreRepository.findSame(centre.getName(),centre.getAddress(),centre.getCity(),centre.getState());
        if(same!=null&&!same.getId().equals(centre.getId())){
            throw new IllegalStateException("This service centre already exists");
        }
    }
}