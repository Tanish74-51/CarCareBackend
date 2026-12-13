package CarCareBackend.src.main.java.carcare.service;
import CarCareBackend.src.main.java.carcare.model.Mechanic;
import CarCareBackend.src.main.java.carcare.model.MechanicApplication;
import CarCareBackend.src.main.java.carcare.model.MechanicApplication.View;
import CarCareBackend.src.main.java.carcare.model.ServiceCentre;
import CarCareBackend.src.main.java.carcare.model.User;
import CarCareBackend.src.main.java.carcare.repository.MechanicApplicationRepository;
import CarCareBackend.src.main.java.carcare.repository.ServiceCentreRepository;
import CarCareBackend.src.main.java.carcare.repository.UserRepository;
import CarCareBackend.src.main.java.carcare.util.Json;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import static CarCareBackend.src.main.java.carcare.model.MechanicApplication.*;
public class MechanicApplicationService extends BaseService{
    private final MechanicApplicationRepository applicationRepository=new MechanicApplicationRepository();
    private final ServiceCentreRepository serviceCentreRepository=new ServiceCentreRepository();
    private final ServiceCentreService serviceCentreService=new ServiceCentreService();
    private final UserRepository userRepository=new UserRepository();
    private static final String[] OPEN={PENDING, INTERVIEW, INTERVIEW_CONFIRMED};
    private static final Map<String, Set<String>> CENTRE_MOVES=Map.of(
            PENDING, Set.of(INTERVIEW, REJECTED),
            INTERVIEW, Set.of(INTERVIEW, REJECTED),
            INTERVIEW_CONFIRMED, Set.of(INTERVIEW, APPROVED, REJECTED)
    );
    private static final Set<String> DECISION_FIELDS=Set.of("status", "note", "interviewAt");
    public record ApplyRequest(UUID serviceCentreId, Integer yearsOfExperience, String message){}
    public record Decision(View view, boolean roleChanged){}
    public View apply(UUID userId, ApplyRequest request){
        User user=found(userRepository.getUser(userId), "User not found");
        if(!User.APPLICANT.equals(user.getRole())){
            throw new IllegalStateException("Only a mechanic account can apply to a service centre. Register as a mechanic first");
        }
        require(request.serviceCentreId(), "Service centre ID is required");
        ServiceCentre centre=found(serviceCentreRepository.getServiceCentre(request.serviceCentreId()), "Service centre not found");
        if(!centre.isVerified()){
            throw new IllegalStateException("This service centre has not been verified yet");
        }
        if(applicationRepository.getOpenByApplicant(userId)!=null){
            throw new IllegalStateException("You already have an application that is still being reviewed");
        }
        int years=require(request.yearsOfExperience(), "Years of experience is required");
        if(years<0||years>60){
            throw new IllegalArgumentException("Years of experience must be between 0 and 60");
        }
        LocalDateTime now=LocalDateTime.now();
        MechanicApplication application=new MechanicApplication();
        application.setId(UUID.randomUUID());
        application.setApplicantUserId(userId);
        application.setServiceCentreId(centre.getId());
        application.setYearsOfExperience(years);
        application.setMessage(optionalText(request.message(), "Message"));
        application.setStatus(PENDING);
        application.setCreatedAt(now);
        application.setUpdatedAt(now);
        applicationRepository.createApplication(application);
        return applicationRepository.getView(application.getId());
    }
    public List<View> getMyApplications(UUID userId){
        return applicationRepository.getViewsByApplicant(userId);
    }
    public View withdraw(UUID id, UUID userId){
        MechanicApplication application=found(applicationRepository.getApplication(id), "Application not found");
        requireOwner(application.getApplicantUserId(), userId);
        LocalDateTime now=LocalDateTime.now();
        if(!applicationRepository.changeStatus(id, OPEN, WITHDRAWN, null, now, now)){
            throw new IllegalStateException("This application is "+application.getStatus()+" and cannot be withdrawn");
        }
        return applicationRepository.getView(id);
    }
    private ServiceCentre centreOf(UUID centreUserId){
        return serviceCentreService.getCentreOfOwner(centreUserId);
    }
    public List<View> getApplications(UUID centreUserId){
        return applicationRepository.getViewsByCentre(centreOf(centreUserId).getId());
    }
    public Decision decide(UUID id, UUID centreUserId, String body){
        ServiceCentre centre=centreOf(centreUserId);
        if(!centre.isVerified()){
            throw new IllegalStateException("Your service centre has not been verified yet");
        }
        MechanicApplication application=found(applicationRepository.getApplication(id), "Application not found");
        if(!application.getServiceCentreId().equals(centre.getId())){
            throw new SecurityException("This application belongs to another service centre");
        }
        JsonNode json=Json.objectBody(body);
        json.fieldNames().forEachRemaining(field->{
            if(!DECISION_FIELDS.contains(field)){
                throw new IllegalArgumentException("Field cannot be modified (or does not exist): "+field);
            }
        });
        JsonNode statusNode=json.get("status");
        if(statusNode==null||!statusNode.isTextual()){
            throw new IllegalArgumentException("Status is required");
        }
        String newStatus=statusNode.asText().trim().toUpperCase(Locale.ROOT);
        JsonNode noteNode=json.get("note");
        if(noteNode!=null&&!noteNode.isNull()&&!noteNode.isTextual()){
            throw new IllegalArgumentException("Note must be text");
        }
        String note=noteNode==null||noteNode.isNull()?null:optionalText(noteNode.asText(), "Note");
        String oldStatus=application.getStatus();
        if(newStatus.equals(APPROVED)&&!oldStatus.equals(INTERVIEW_CONFIRMED)){
            throw new IllegalStateException("The applicant has to accept an interview time before you can approve them");
        }
        if(!CENTRE_MOVES.getOrDefault(oldStatus, Set.of()).contains(newStatus)){
            throw new IllegalStateException("An application cannot go from "+oldStatus+" to "+newStatus);
        }
        LocalDateTime now=LocalDateTime.now();
        LocalDateTime interviewAt=parseInterviewTime(json.get("interviewAt"));
        if(newStatus.equals(INTERVIEW)){
            if(interviewAt==null){
                throw new IllegalArgumentException("Interview date and time (interviewAt) is required");
            }
            if(!interviewAt.isAfter(now)){
                throw new IllegalArgumentException("The interview has to be in the future");
            }
        }else if(interviewAt!=null){
            throw new IllegalArgumentException("An interview time can only be set when you schedule an interview");
        }
        boolean changed;
        boolean roleChanged=false;
        if(newStatus.equals(INTERVIEW)){
            changed=applicationRepository.scheduleInterview(id, new String[]{oldStatus}, interviewAt, note, now);
        }else if(newStatus.equals(APPROVED)){
            User applicant=found(userRepository.getUser(application.getApplicantUserId()), "Applicant not found");

            Mechanic mechanic=new Mechanic();
            mechanic.setId(UUID.randomUUID());
            mechanic.setName(applicant.getName());
            mechanic.setPhoneNumber(applicant.getPhoneNumber());
            mechanic.setEmail(applicant.getEmail());
            mechanic.setYearsOfExperience(application.getYearsOfExperience());
            mechanic.setServiceCentreId(centre.getId());
            mechanic.setAddress(centre.getAddress());
            mechanic.setCity(centre.getCity());
            mechanic.setState(centre.getState());
            mechanic.setPostalCode(centre.getPostalCode());
            changed=applicationRepository.approve(id, applicant.getId(), mechanic, note, now);
            roleChanged=changed;
        }else{
            LocalDateTime decidedAt=newStatus.equals(REJECTED)?now:null;
            changed=applicationRepository.changeStatus(id, new String[]{oldStatus}, newStatus, note, decidedAt, now);
        }
        if(!changed){
            throw new IllegalStateException("This application was just changed by someone else. Reload it and try again.");
        }
        return new Decision(applicationRepository.getView(id), roleChanged);
    }

    public View respondToInterview(UUID id, UUID userId, boolean accept){
        MechanicApplication application=found(applicationRepository.getApplication(id), "Application not found");
        requireOwner(application.getApplicantUserId(), userId);
        if(!application.getStatus().equals(INTERVIEW)){
            throw new IllegalStateException("There is no interview time waiting for your answer (status: "+application.getStatus()+")");
        }
        LocalDateTime now=LocalDateTime.now();
        if(accept&&application.getInterviewAt()!=null&&application.getInterviewAt().isBefore(now)){
            throw new IllegalStateException("That interview time has already passed. Ask the centre for a new time.");
        }
        if(!applicationRepository.answerInterview(id, userId, accept, now)){
            throw new IllegalStateException("This application was just changed. Reload it and try again.");
        }
        return applicationRepository.getView(id);
    }
    private LocalDateTime parseInterviewTime(JsonNode node){
        if(node==null||node.isNull()){
            return null;
        }
        if(!node.isTextual()){
            throw new IllegalArgumentException("Interview time must be text like 2026-12-20T15:00");
        }
        try{
            return LocalDateTime.parse(node.asText().trim());
        }catch(DateTimeParseException e){
            throw new IllegalArgumentException("Interview time must look like 2026-12-20T15:00");
        }
    }
}