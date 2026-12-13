package CarCareBackend.src.main.java.carcare.repository;
import CarCareBackend.src.main.java.carcare.config.Database;
import CarCareBackend.src.main.java.carcare.model.Mechanic;
import CarCareBackend.src.main.java.carcare.model.MechanicApplication;
import CarCareBackend.src.main.java.carcare.model.MechanicApplication.View;
import CarCareBackend.src.main.java.carcare.model.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
public class MechanicApplicationRepository extends BaseRepository{
    private static final String SELECT_VIEW =
            "SELECT a.*, u.name AS applicant_name, u.phone_number AS applicant_phone, u.email AS applicant_email, c.name AS centre_name "
                    + "FROM mechanic_applications a "
                    + "JOIN users u ON u.id=a.applicant_user_id "
                    + "JOIN service_centres c ON c.id=a.service_centre_id ";
    private MechanicApplication map(ResultSet rs) throws SQLException{
        MechanicApplication application=new MechanicApplication();
        application.setId(uuid(rs, "id"));
        application.setApplicantUserId(uuid(rs, "applicant_user_id"));
        application.setServiceCentreId(uuid(rs, "service_centre_id"));
        application.setYearsOfExperience(rs.getInt("years_of_experience"));
        application.setMessage(rs.getString("message"));
        application.setStatus(rs.getString("status"));
        application.setCentreNote(rs.getString("centre_note"));
        application.setInterviewAt(time(rs, "interview_at"));
        application.setCreatedAt(time(rs, "created_at"));
        application.setUpdatedAt(time(rs, "updated_at"));
        application.setDecidedAt(time(rs, "decided_at"));
        return application;
    }
    private View mapView(ResultSet rs) throws SQLException{
        return new View(map(rs), rs.getString("applicant_name"), rs.getString("applicant_phone"),
                rs.getString("applicant_email"), rs.getString("centre_name"));
    }
    public void createApplication(MechanicApplication application){
        execute("INSERT INTO mechanic_applications (id, applicant_user_id, service_centre_id, years_of_experience, message, status, centre_note, created_at, updated_at, decided_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?)",
                application.getId(), application.getApplicantUserId(), application.getServiceCentreId(), application.getYearsOfExperience(),
                application.getMessage(), application.getStatus(), application.getCentreNote(),
                application.getCreatedAt(), application.getUpdatedAt(), application.getDecidedAt());
    }
    public MechanicApplication getApplication(UUID id){
        return queryOne("SELECT * FROM mechanic_applications WHERE id=?", this::map, id);
    }
    public View getView(UUID id){
        return queryOne(SELECT_VIEW+"WHERE a.id=?", this::mapView, id);
    }

    public MechanicApplication getOpenByApplicant(UUID applicantUserId){
        return queryOne("SELECT * FROM mechanic_applications WHERE applicant_user_id=? AND status IN ('PENDING','INTERVIEW','INTERVIEW_CONFIRMED')",
                this::map, applicantUserId);
    }
    public List<View> getViewsByApplicant(UUID applicantUserId){
        return query(SELECT_VIEW+"WHERE a.applicant_user_id=? ORDER BY a.created_at DESC", this::mapView, applicantUserId);
    }
    public List<View> getViewsByCentre(UUID serviceCentreId){
        return query(SELECT_VIEW+"WHERE a.service_centre_id=? ORDER BY a.created_at DESC", this::mapView, serviceCentreId);
    }

    public boolean changeStatus(UUID id, String[] from, String to, String note, LocalDateTime decidedAt, LocalDateTime now){
        String placeholders=String.join(",", Arrays.stream(from).map(s->"?").toList());
        Object[] params=new Object[5+from.length];
        params[0]=to;
        params[1]=note;
        params[2]=decidedAt;
        params[3]=now;
        params[4]=id;
        System.arraycopy(from, 0, params, 5, from.length);
        return execute("UPDATE mechanic_applications SET status=?, centre_note=COALESCE(?, centre_note), decided_at=COALESCE(?, decided_at), updated_at=? "
                + "WHERE id=? AND status IN ("+placeholders+")", params)==1;
    }

    public boolean scheduleInterview(UUID id, String[] from, LocalDateTime interviewAt, String note, LocalDateTime now){
        String placeholders=String.join(",", Arrays.stream(from).map(s->"?").toList());
        Object[] params=new Object[4+from.length];
        params[0]=interviewAt;
        params[1]=note;
        params[2]=now;
        params[3]=id;
        System.arraycopy(from, 0, params, 4, from.length);
        return execute("UPDATE mechanic_applications SET status='INTERVIEW', interview_at=?, centre_note=COALESCE(?, centre_note), updated_at=? "
                + "WHERE id=? AND status IN ("+placeholders+")", params)==1;
    }

    public boolean answerInterview(UUID id, UUID applicantUserId, boolean accept, LocalDateTime now){
        String sql=accept
                ? "UPDATE mechanic_applications SET status='INTERVIEW_CONFIRMED', updated_at=? WHERE id=? AND applicant_user_id=? AND status='INTERVIEW'"
                : "UPDATE mechanic_applications SET status='PENDING', interview_at=NULL, updated_at=? WHERE id=? AND applicant_user_id=? AND status='INTERVIEW'";
        return execute(sql, now, id, applicantUserId)==1;
    }

    public boolean approve(UUID applicationId, UUID applicantUserId, Mechanic mechanic, String note, LocalDateTime now){
        return transaction(connection->{
            int changed=update(connection,
                    "UPDATE mechanic_applications SET status='APPROVED', centre_note=COALESCE(?, centre_note), decided_at=?, updated_at=? "
                            + "WHERE id=? AND status='INTERVIEW_CONFIRMED'",
                    note, now, now, applicationId);
            if(changed!=1){
                return false;
            }
            int promoted=update(connection,
                    "UPDATE users SET role=?, updated_at=? WHERE id=? AND role=?",
                    User.MECHANIC, now, applicantUserId, User.APPLICANT);
            if(promoted!=1){
                throw new IllegalStateException("This applicant's account can no longer become a mechanic");
            }
            update(connection,
                    "INSERT INTO mechanics (id, name, phone_number, email, years_of_experience, service_centre_id, available, accepting_requests, busy_until, address, city, state, postal_code, user_id) "
                            + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    mechanic.getId(), mechanic.getName(), mechanic.getPhoneNumber(), mechanic.getEmail(), mechanic.getYearsOfExperience(),
                    mechanic.getServiceCentreId(), mechanic.isAvailable(), mechanic.isAcceptingRequests(), mechanic.getBusyUntil(),
                    mechanic.getAddress(), mechanic.getCity(), mechanic.getState(), mechanic.getPostalCode(), applicantUserId);
            return true;
        });
    }

    public UUID removeMechanic(UUID mechanicId, UUID serviceCentreId, LocalDateTime now){
        return transaction(connection->{
            String userId;
            try(PreparedStatement statement=connection.prepareStatement(
                    "SELECT user_id FROM mechanics WHERE id=? AND service_centre_id=? FOR UPDATE")){
                statement.setString(1, mechanicId.toString());
                statement.setString(2, serviceCentreId.toString());
                try(ResultSet rs=statement.executeQuery()){
                    if(!rs.next()){
                        throw new NoSuchElementException("Mechanic not found at your service centre");
                    }
                    userId=rs.getString("user_id");
                }
            }
            try(PreparedStatement statement=connection.prepareStatement(
                    "SELECT COUNT(*) FROM assistance_requests WHERE mechanic_id=? AND status IN ('ACCEPTED','ON_THE_WAY','ARRIVED','IN_PROGRESS')")){
                statement.setString(1, mechanicId.toString());
                try(ResultSet rs=statement.executeQuery()){
                    rs.next();
                    if(rs.getInt(1)>0){
                        throw new IllegalStateException("This mechanic is on an assistance job and cannot be removed yet");
                    }
                }
            }
            update(connection, "DELETE FROM mechanics WHERE id=?", mechanicId);
            if(userId!=null){
                update(connection, "UPDATE users SET role=?, updated_at=? WHERE id=? AND role=?",
                        User.APPLICANT, now, UUID.fromString(userId), User.MECHANIC);
            }
            return userId==null?null:UUID.fromString(userId);
        });
    }

    private interface Work<T>{
        T run(Connection connection) throws SQLException;
    }
    private <T> T transaction(Work<T> work){
        try(Connection connection=Database.getConnection()){
            connection.setAutoCommit(false);
            try{
                T result=work.run(connection);
                if(Boolean.FALSE.equals(result)){
                    connection.rollback();      // nothing changed (already decided): leave no half-done work
                }else{
                    connection.commit();
                }
                return result;
            }catch(SQLIntegrityConstraintViolationException e){
                connection.rollback();
                throw new IllegalStateException("This record conflicts with other data");
            }catch(RuntimeException|SQLException e){
                connection.rollback();
                if(e instanceof RuntimeException runtime){
                    throw runtime;
                }
                throw new RuntimeException("Database error", e);
            }finally{
                connection.setAutoCommit(true);
            }
        }catch(SQLException e){
            throw new RuntimeException("Database error", e);
        }
    }
    private static int update(Connection connection, String sql, Object... params) throws SQLException{
        try(PreparedStatement statement=connection.prepareStatement(sql)){
            for(int i=0; i<params.length; i++){
                Object value=params[i];
                if(value instanceof UUID){
                    value=value.toString();
                }else if(value instanceof LocalDateTime time){
                    value=Timestamp.valueOf(time);
                }
                statement.setObject(i+1, value);
            }
            return statement.executeUpdate();
        }
    }
}