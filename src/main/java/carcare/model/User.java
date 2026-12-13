package CarCareBackend.src.main.java.carcare.model;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import java.util.UUID;

public class User{
    public static final String ADMIN="ADMIN";
    public static final String USER="USER";
    public static final String MECHANIC="MECHANIC";
    public static final String APPLICANT="MECHANIC_APPLICANT";
    public static final String CENTRE="CENTRE";
    private UUID id;
    private String name;
    private String email;
    private String phoneNumber;
    private String address;
    private String city;
    private String state;
    private String role=USER;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @JsonProperty(access=JsonProperty.Access.WRITE_ONLY)
    private String password;
    @JsonIgnore
    private String passwordHash;
    @JsonIgnore
    private LocalDateTime busyUntil;
    public User(){
        this.id=UUID.randomUUID();
        this.createdAt=LocalDateTime.now();
        this.updatedAt=LocalDateTime.now();
    }
    public UUID getId(){ return id; }
    public void setId(UUID id){ this.id=id; }
    public String getName(){ return name; }
    public void setName(String name){ this.name=name; }
    public String getEmail(){ return email; }
    public void setEmail(String email){ this.email=email; }
    public String getPhoneNumber(){ return phoneNumber; }
    public void setPhoneNumber(String phoneNumber){ this.phoneNumber=phoneNumber; }
    public String getAddress(){ return address; }
    public void setAddress(String address){ this.address=address; }
    public String getCity(){ return city; }
    public void setCity(String city){ this.city=city; }
    public String getState(){ return state; }
    public void setState(String state){ this.state=state; }
    public String getRole(){ return role; }
    public void setRole(String role){ this.role=role; }
    public LocalDateTime getCreatedAt(){ return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt){ this.createdAt=createdAt; }
    public LocalDateTime getUpdatedAt(){ return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt){ this.updatedAt=updatedAt; }
    public String getPassword(){ return password; }
    public void setPassword(String password){ this.password=password; }
    public String getPasswordHash(){ return passwordHash; }
    public void setPasswordHash(String passwordHash){ this.passwordHash=passwordHash; }
    public LocalDateTime getBusyUntil(){ return busyUntil; }
    public void setBusyUntil(LocalDateTime busyUntil){ this.busyUntil=busyUntil; }
}
