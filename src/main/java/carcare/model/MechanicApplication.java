package CarCareBackend.src.main.java.carcare.model;
import java.time.LocalDateTime;
import java.util.UUID;
public class MechanicApplication{
    public static final String PENDING="PENDING";
    public static final String INTERVIEW="INTERVIEW";
    public static final String INTERVIEW_CONFIRMED="INTERVIEW_CONFIRMED";
    public static final String APPROVED="APPROVED";
    public static final String REJECTED="REJECTED";
    public static final String WITHDRAWN="WITHDRAWN";
    private UUID id;
    private UUID applicantUserId;
    private UUID serviceCentreId;
    private int yearsOfExperience;
    private String message;
    private String status;
    private LocalDateTime interviewAt;
    private String centreNote;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime decidedAt;

    public record View(MechanicApplication application, String applicantName, String applicantPhone,
                       String applicantEmail, String centreName){}
    public MechanicApplication(){
        this.id=UUID.randomUUID();
        this.createdAt=LocalDateTime.now();
        this.updatedAt=LocalDateTime.now();
    }
    public UUID getId(){ return id; }
    public void setId(UUID id){ this.id=id; }
    public UUID getApplicantUserId(){ return applicantUserId; }
    public void setApplicantUserId(UUID applicantUserId){ this.applicantUserId=applicantUserId; }
    public UUID getServiceCentreId(){ return serviceCentreId; }
    public void setServiceCentreId(UUID serviceCentreId){ this.serviceCentreId=serviceCentreId; }
    public int getYearsOfExperience(){ return yearsOfExperience; }
    public void setYearsOfExperience(int yearsOfExperience){ this.yearsOfExperience=yearsOfExperience; }
    public String getMessage(){ return message; }
    public void setMessage(String message){ this.message=message; }
    public String getStatus(){ return status; }
    public void setStatus(String status){ this.status=status; }
    public LocalDateTime getInterviewAt(){ return interviewAt; }
    public void setInterviewAt(LocalDateTime interviewAt){ this.interviewAt=interviewAt; }
    public String getCentreNote(){ return centreNote; }
    public void setCentreNote(String centreNote){ this.centreNote=centreNote; }
    public LocalDateTime getCreatedAt(){ return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt){ this.createdAt=createdAt; }
    public LocalDateTime getUpdatedAt(){ return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt){ this.updatedAt=updatedAt; }
    public LocalDateTime getDecidedAt(){ return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt){ this.decidedAt=decidedAt; }
}