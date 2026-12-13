package CarCareBackend.src.main.java.carcare.config;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
public class Database{

    private static final String URL=env("DB_URL", "jdbc:mysql://localhost:3306/carcare?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true");
    private static final String USER=env("DB_USER", "root");
    private static final String PASSWORD=env("DB_PASSWORD", "");

    private static final String[] SCHEMA={
            "CREATE TABLE IF NOT EXISTS users (id VARCHAR(36) PRIMARY KEY, name VARCHAR(255), email VARCHAR(255) NOT NULL UNIQUE, phone_number VARCHAR(255), address VARCHAR(255), city VARCHAR(255), state VARCHAR(255), created_at DATETIME, updated_at DATETIME, "
                    + "password_hash VARCHAR(255), role VARCHAR(20) NOT NULL DEFAULT 'USER', busy_until DATETIME)",
            "CREATE TABLE IF NOT EXISTS service_centres (id VARCHAR(36) PRIMARY KEY, name VARCHAR(255), phone_number VARCHAR(255), email VARCHAR(255), address VARCHAR(255), city VARCHAR(255), state VARCHAR(255), postal_code VARCHAR(255), services VARCHAR(2000), vehicle_types VARCHAR(2000), emergency_service BOOLEAN, opening_time VARCHAR(255), closing_time VARCHAR(255), accepting_vehicles BOOLEAN, verified BOOLEAN, created_at DATETIME, updated_at DATETIME)",
            "CREATE TABLE IF NOT EXISTS mechanics (id VARCHAR(36) PRIMARY KEY, name VARCHAR(255), phone_number VARCHAR(255), email VARCHAR(255), years_of_experience INT, service_centre_id VARCHAR(36), available BOOLEAN, accepting_requests BOOLEAN, busy_until DATETIME, address VARCHAR(255), city VARCHAR(255), state VARCHAR(255), postal_code VARCHAR(255), "
                    + "FOREIGN KEY (service_centre_id) REFERENCES service_centres(id) ON DELETE SET NULL)",
            "CREATE TABLE IF NOT EXISTS vehicles (id VARCHAR(36) PRIMARY KEY, owner_id VARCHAR(36) NOT NULL, registration_number VARCHAR(255) NOT NULL UNIQUE, manufacturer VARCHAR(255), model VARCHAR(255), manufacturing_year INT, fuel_type VARCHAR(255), vehicle_type VARCHAR(255), "
                    + "FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE)",
            "CREATE TABLE IF NOT EXISTS service_visits (id VARCHAR(36) PRIMARY KEY, vehicle_id VARCHAR(36) NOT NULL, mechanic_id VARCHAR(36), service_centre_id VARCHAR(36) NOT NULL, service_type VARCHAR(255), description VARCHAR(2000), status VARCHAR(255), scheduled_at DATETIME, completed_at DATETIME, cost DOUBLE PRECISION, notes VARCHAR(2000), created_at DATETIME, updated_at DATETIME, "
                    + "FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY (service_centre_id) REFERENCES service_centres(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY (mechanic_id) REFERENCES mechanics(id) ON DELETE SET NULL)",
            "CREATE TABLE IF NOT EXISTS assistance_requests (id VARCHAR(36) PRIMARY KEY, user_id VARCHAR(36) NOT NULL, vehicle_id VARCHAR(36) NOT NULL, mechanic_id VARCHAR(36), assistance_type VARCHAR(255), description VARCHAR(2000), status VARCHAR(255), address VARCHAR(255), city VARCHAR(255), state VARCHAR(255), requested_at DATETIME, accepted_at DATETIME, completed_at DATETIME, estimated_cost DOUBLE PRECISION, final_cost DOUBLE PRECISION, created_at DATETIME, updated_at DATETIME, "
                    + "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY (mechanic_id) REFERENCES mechanics(id) ON DELETE SET NULL)",
            "CREATE TABLE IF NOT EXISTS pings (id VARCHAR(36) PRIMARY KEY, user_id VARCHAR(36) NOT NULL, vehicle_id VARCHAR(36) NOT NULL, title VARCHAR(255), description VARCHAR(2000), status VARCHAR(255), address VARCHAR(255), city VARCHAR(255), state VARCHAR(255), accepted_by VARCHAR(36), accepted_at DATETIME, completed_at DATETIME, created_at DATETIME, updated_at DATETIME, "
                    + "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY (accepted_by) REFERENCES users(id) ON DELETE SET NULL)",
            "CREATE TABLE IF NOT EXISTS mechanic_applications (id VARCHAR(36) PRIMARY KEY, applicant_user_id VARCHAR(36) NOT NULL, service_centre_id VARCHAR(36) NOT NULL, years_of_experience INT, message VARCHAR(2000), status VARCHAR(20) NOT NULL, centre_note VARCHAR(2000), created_at DATETIME, updated_at DATETIME, decided_at DATETIME, "
                    + "FOREIGN KEY (applicant_user_id) REFERENCES users(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY (service_centre_id) REFERENCES service_centres(id) ON DELETE CASCADE)"
    };

    private static final String[][] COLUMNS={
            {"users", "password_hash", "VARCHAR(255)"},
            {"users", "role", "VARCHAR(20) NOT NULL DEFAULT 'USER'"},
            {"users", "busy_until", "DATETIME"},
            {"mechanics", "available", "BOOLEAN DEFAULT TRUE"},
            {"mechanics", "accepting_requests", "BOOLEAN DEFAULT TRUE"},
            {"mechanics", "busy_until", "DATETIME"},
            {"service_centres", "owner_user_id", "VARCHAR(36) UNIQUE"},
            {"mechanics", "user_id", "VARCHAR(36) UNIQUE"},
            {"service_centres", "owner_name", "VARCHAR(255)"},
            {"service_centres", "owner_phone", "VARCHAR(255)"},
            {"mechanic_applications", "interview_at", "DATETIME"}
    };

    private static String env(String name, String fallback){
        String value=System.getenv(name);
        return (value==null||value.isBlank())?fallback:value;
    }

    private static final HikariDataSource POOL=createPool();

    private static HikariDataSource createPool(){
        HikariConfig config=new HikariConfig();
        config.setPoolName("carcare");
        config.setJdbcUrl(URL);
        config.setUsername(USER);
        config.setPassword(PASSWORD);
        config.setMaximumPoolSize(poolSize());
        config.setConnectionTimeout(10_000);
        config.setInitializationFailTimeout(-1);
        return new HikariDataSource(config);
    }

    private static int poolSize(){
        String value=System.getenv("DB_POOL_SIZE");
        try{
            return (value==null||value.isBlank())?10:Integer.parseInt(value.trim());
        }
        catch(NumberFormatException e){
            return 10;
        }
    }

    public static Connection getConnection() throws SQLException{
        return POOL.getConnection();
    }

    public static void closePool(){
        POOL.close();
    }

    public static void init(){
        try(Connection connection=getConnection();
            Statement statement=connection.createStatement()){
            for(String sql:SCHEMA){
                statement.execute(sql);
            }
            for(String[] column:COLUMNS){
                addColumnIfMissing(connection, statement, column[0], column[1], column[2]);
            }
        }
        catch(SQLException e){
            throw new RuntimeException("Could not initialise database", e);
        }
    }
    private static void addColumnIfMissing(Connection connection, Statement statement, String table, String column, String definition) throws SQLException{
        String check="SELECT COUNT(*) FROM information_schema.columns "
                + "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?";
        try(java.sql.PreparedStatement ps=connection.prepareStatement(check)){
            ps.setString(1, table);
            ps.setString(2, column);
            try(java.sql.ResultSet rs=ps.executeQuery()){
                rs.next();
                if(rs.getInt(1)==0){
                    statement.execute("ALTER TABLE "+table+" ADD COLUMN "+column+" "+definition);
                    System.out.println("Database updated: added "+table+"."+column);
                }
            }
        }
    }
}