package CarCareBackend.src.main.java.carcare.model;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
public class ServiceCentre{
    private UUID id;
    private String name;
    private String phoneNumber;
    private String email;
    private String address;
    private String city;
    private String state;
    private String postalCode;
    private List<String> services;
    private List<String> vehicleTypes;
    private boolean emergencyService;
    private String openingTime;
    private String closingTime;
    private boolean acceptingVehicles;
    private boolean verified;
    private String ownerName;
    private String ownerPhone;
    @JsonIgnore
    private UUID ownerUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    public ServiceCentre(){
        this.id=UUID.randomUUID();
        this.createdAt=LocalDateTime.now();
        this.updatedAt=LocalDateTime.now();
    }
    public UUID getId(){
        return id;
    }
    public void setId(UUID id){
        this.id=id;
    }
    public String getName(){
        return name;
    }
    public void setName(String name){
        this.name=name;
    }
    public String getPhoneNumber(){
        return phoneNumber;
    }
    public void setPhoneNumber(String phoneNumber){
        this.phoneNumber=phoneNumber;
    }
    public String getEmail(){
        return email;
    }
    public void setEmail(String email){
        this.email=email;
    }
    public String getAddress(){
        return address;
    }
    public void setAddress(String address){
        this.address=address;
    }
    public String getCity(){
        return city;
    }
    public void setCity(String city){
        this.city=city;
    }
    public String getState(){
        return state;
    }
    public void setState(String state){
        this.state=state;
    }
    public String getPostalCode(){
        return postalCode;
    }
    public void setPostalCode(String postalCode){
        this.postalCode=postalCode;
    }
    public List<String> getServices(){
        return services;
    }
    public void setServices(List<String> services){
        this.services=services;
    }
    public List<String> getVehicleTypes(){
        return vehicleTypes;
    }
    public void setVehicleTypes(List<String> vehicleTypes){
        this.vehicleTypes=vehicleTypes;
    }
    public boolean isEmergencyService(){
        return emergencyService;
    }
    public void setEmergencyService(boolean emergencyService){
        this.emergencyService=emergencyService;
    }
    public String getOpeningTime(){
        return openingTime;
    }
    public void setOpeningTime(String openingTime){
        this.openingTime=openingTime;
    }
    public String getClosingTime(){
        return closingTime;
    }
    public void setClosingTime(String closingTime){
        this.closingTime=closingTime;
    }
    public boolean isAcceptingVehicles(){
        return acceptingVehicles;
    }
    public void setAcceptingVehicles(boolean acceptingVehicles){
        this.acceptingVehicles=acceptingVehicles;
    }
    public boolean isVerified(){
        return verified;
    }
    public void setVerified(boolean verified){
        this.verified=verified;
    }
    public String getOwnerName(){
        return ownerName;
    }
    public void setOwnerName(String ownerName){
        this.ownerName=ownerName;
    }
    public String getOwnerPhone(){
        return ownerPhone;
    }
    public void setOwnerPhone(String ownerPhone){
        this.ownerPhone=ownerPhone;
    }
    public UUID getOwnerUserId(){
        return ownerUserId;
    }
    public void setOwnerUserId(UUID ownerUserId){
        this.ownerUserId=ownerUserId;
    }
    public LocalDateTime getCreatedAt(){
        return createdAt;
    }
    public void setCreatedAt(LocalDateTime createdAt){
        this.createdAt=createdAt;
    }
    public LocalDateTime getUpdatedAt(){
        return updatedAt;
    }
    public void setUpdatedAt(LocalDateTime updatedAt){
        this.updatedAt=updatedAt;
    }
}