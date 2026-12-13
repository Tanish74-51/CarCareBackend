package CarCareBackend.src.main.java.carcare.repository;
import CarCareBackend.src.main.java.carcare.model.Ping;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
public class PingRepository extends BaseRepository{
    public static final int EXPIRY_SECONDS=60;

    private Ping map(ResultSet rs) throws SQLException{
        Ping ping=new Ping();
        ping.setId(uuid(rs, "id"));
        ping.setUserId(uuid(rs, "user_id"));
        ping.setVehicleId(uuid(rs, "vehicle_id"));
        ping.setTitle(rs.getString("title"));
        ping.setDescription(rs.getString("description"));
        ping.setStatus(rs.getString("status"));
        ping.setAddress(rs.getString("address"));
        ping.setCity(rs.getString("city"));
        ping.setState(rs.getString("state"));
        ping.setAcceptedBy(uuid(rs, "accepted_by"));
        ping.setAcceptedAt(time(rs, "accepted_at"));
        ping.setCompletedAt(time(rs, "completed_at"));
        ping.setCreatedAt(time(rs, "created_at"));
        ping.setUpdatedAt(time(rs, "updated_at"));
        return ping;
    }

    public List<Ping> getAllPings(){
        return query("SELECT * FROM pings", this::map);
    }

    public Ping getPing(UUID id){
        return queryOne("SELECT * FROM pings WHERE id=?", this::map, id);
    }

    public void createPing(Ping ping){
        execute("INSERT INTO pings (id, user_id, vehicle_id, title, description, status, address, city, state, accepted_by, accepted_at, completed_at, created_at, updated_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                ping.getId(), ping.getUserId(), ping.getVehicleId(), ping.getTitle(), ping.getDescription(), ping.getStatus(), ping.getAddress(), ping.getCity(), ping.getState(), ping.getAcceptedBy(), ping.getAcceptedAt(), ping.getCompletedAt(), ping.getCreatedAt(), ping.getUpdatedAt());
    }

    public void replacePing(UUID id, Ping ping){
        execute("UPDATE pings SET user_id=?, vehicle_id=?, title=?, description=?, status=?, address=?, city=?, state=?, accepted_by=?, accepted_at=?, completed_at=?, created_at=?, updated_at=? WHERE id=?",
                ping.getUserId(), ping.getVehicleId(), ping.getTitle(), ping.getDescription(), ping.getStatus(), ping.getAddress(), ping.getCity(), ping.getState(), ping.getAcceptedBy(), ping.getAcceptedAt(), ping.getCompletedAt(), ping.getCreatedAt(), ping.getUpdatedAt(), id);
    }

    public List<Ping> getPingsForUser(UUID userId){
        return query("SELECT * FROM pings WHERE user_id=? OR accepted_by=? ORDER BY created_at DESC", this::map, userId, userId);
    }

    public List<Ping> getStale(LocalDateTime cutoff){
        return query("SELECT * FROM pings WHERE status='ACTIVE' AND created_at<?", this::map, cutoff);
    }
    public void expire(LocalDateTime cutoff){
        execute("UPDATE pings SET status='EXPIRED', updated_at=? WHERE status='ACTIVE' AND created_at<?", LocalDateTime.now(), cutoff);
    }
    public boolean claimPing(UUID id, UUID helperId, LocalDateTime now){
        return execute("UPDATE pings SET accepted_by=?, accepted_at=?, status='ACCEPTED', updated_at=? "
                + "WHERE id=? AND status='ACTIVE' AND created_at>=?", helperId, now, now, id, now.minusSeconds(EXPIRY_SECONDS))==1;
    }

    public List<Ping> getOpenInArea(String city, String state, UUID excludedUserId){
        return query("SELECT * FROM pings WHERE status='ACTIVE' AND LOWER(city)=LOWER(?) AND LOWER(state)=LOWER(?) AND user_id<>? AND created_at>=? ORDER BY created_at ASC",
                this::map, city, state, excludedUserId, LocalDateTime.now().minusSeconds(EXPIRY_SECONDS));
    }

    public List<Ping> getActiveForHelper(UUID helperId, UUID excludedPingId){
        return query("SELECT * FROM pings WHERE accepted_by=? AND id<>? AND status IN ('ACCEPTED','ON_THE_WAY','ARRIVED')", this::map, helperId, excludedPingId);
    }
}