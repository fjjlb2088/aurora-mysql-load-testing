import java.sql.*;
import java.util.Random;
import java.util.concurrent.*;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

public class ConfigurableLoad {
    private static HikariDataSource dataSource;
    private static int totalQPS;
    private static int selectPerSec;
    private static int insertPerSec;
    private static int update2kPerSec;
    private static int update60kPerSec;
    private static int connectionCount;
    
    static {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:mysql://10.0.5.158:6033/jytest?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&useInformationSchema=true&pinGlobalTxToPhysicalConnection=true&useLocalSessionState=true&useLocalTransactionState=true");
        config.setUsername("admin");
        config.setPassword("Demo1234");
        config.setConnectionTimeout(30000);
        config.setIdleTimeout(600000);
        config.setMaxLifetime(1800000);
        config.setInitializationFailTimeout(-1);
        config.setAutoCommit(true);
        config.setConnectionTestQuery("SELECT 1");
        dataSource = new HikariDataSource(config);
    }
    
    public static void main(String[] args) {
        if (args.length != 6) {
            System.out.println("Usage: java ConfigurableLoad <totalQPS> <connectionCount> <selectPerSec> <insertPerSec> <update2kPerSec> <update60kPerSec>");
            System.exit(1);
        }
        
        totalQPS = Integer.parseInt(args[0]);
        connectionCount = Integer.parseInt(args[1]);
        selectPerSec = Integer.parseInt(args[2]);
        insertPerSec = Integer.parseInt(args[3]);
        update2kPerSec = Integer.parseInt(args[4]);
        update60kPerSec = Integer.parseInt(args[5]);
        
        // Update connection pool size
        ((HikariDataSource)dataSource).getHikariConfigMXBean().setMaximumPoolSize(connectionCount);
        ((HikariDataSource)dataSource).getHikariConfigMXBean().setMinimumIdle(connectionCount);
        
        ExecutorService executor = Executors.newFixedThreadPool(connectionCount);
        
        System.out.println("Starting ConfigurableLoad:");
        System.out.println("Total QPS: " + totalQPS);
        System.out.println("Connections: " + connectionCount);
        System.out.println("SELECT/sec: " + selectPerSec);
        System.out.println("INSERT/sec: " + insertPerSec);
        System.out.println("UPDATE 2K/sec: " + update2kPerSec);
        System.out.println("UPDATE 60K/sec: " + update60kPerSec);
        
        for (int i = 0; i < connectionCount; i++) {
            executor.submit(new WorkerThread(i));
        }
        
        try {
            Thread.sleep(Long.MAX_VALUE);
        } catch (InterruptedException e) {
            executor.shutdown();
        }
    }
    
    static class WorkerThread implements Runnable {
        private Random random = new Random();
        private String text2k = "A".repeat(2048);
        private String text60k = "A".repeat(61440);
        private int threadId;
        
        public WorkerThread(int threadId) {
            this.threadId = threadId;
        }
        
        public void run() {
            while (true) {
                long startTime = System.currentTimeMillis();
                int selectCount = 0, insertCount = 0, update2kCount = 0, update60kCount = 0;
                
                // Calculate operations per thread per second
                int threadQPS = totalQPS / connectionCount;
                int threadSelect = selectPerSec / connectionCount;
                int threadInsert = insertPerSec / connectionCount;
                int threadUpdate2k = update2kPerSec / connectionCount;
                int threadUpdate60k = update60kPerSec / connectionCount;
                
                // Execute operations
                for (int i = 0; i < threadQPS; i++) {
                    try (Connection conn = dataSource.getConnection()) {
                        if (selectCount < threadSelect) {
                            // SELECT
                            PreparedStatement stmt = conn.prepareStatement("SELECT * FROM user_profiles WHERE profile_id=?");
                            stmt.setInt(1, random.nextInt(1000000) + 1);
                            ResultSet rs = stmt.executeQuery();
                            if(rs.next()) rs.getInt(1);
                            rs.close();
                            stmt.close();
                            selectCount++;
                        } else if (insertCount < threadInsert) {
                            // INSERT
                            PreparedStatement stmt = conn.prepareStatement("INSERT INTO user_profiles (user_level, experience_points, total_score, login_count, description_long, full_name, phone_number, country_code, gender, additional_info) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
                            stmt.setInt(1, random.nextInt(100) + 1);
                            stmt.setInt(2, random.nextInt(10000));
                            stmt.setInt(3, random.nextInt(100000));
                            stmt.setInt(4, random.nextInt(1000));
                            stmt.setString(5, "Description" + random.nextInt(1000));
                            stmt.setString(6, "User" + random.nextInt(1000000));
                            stmt.setString(7, "1" + String.format("%010d", random.nextInt(1000000000)));
                            stmt.setString(8, "CN");
                            stmt.setString(9, random.nextBoolean() ? "M" : "F");
                            stmt.setString(10, text2k);
                            stmt.executeUpdate();
                            stmt.close();
                            insertCount++;
                        } else if (update2kCount < threadUpdate2k) {
                            // UPDATE 2K
                            PreparedStatement stmt = conn.prepareStatement("UPDATE user_profiles SET additional_info=? WHERE profile_id=?");
                            stmt.setString(1, text2k);
                            stmt.setInt(2, random.nextInt(1000000) + 1);
                            stmt.executeUpdate();
                            stmt.close();
                            update2kCount++;
                        } else if (update60kCount < threadUpdate60k) {
                            // UPDATE 60K
                            PreparedStatement stmt = conn.prepareStatement("UPDATE user_profiles SET additional_info=? WHERE profile_id=?");
                            stmt.setString(1, text60k);
                            stmt.setInt(2, random.nextInt(1000000) + 1);
                            stmt.executeUpdate();
                            stmt.close();
                            update60kCount++;
                        }
                    } catch (Exception e) {
                        // Ignore errors
                    }
                }
                
                long elapsed = System.currentTimeMillis() - startTime;
                if (elapsed % 5000 < 1000) {
                    System.out.println("Thread-" + threadId + " completed " + threadQPS + " queries in " + elapsed + "ms - SEL:" + selectCount + " INS:" + insertCount + " UPD2K:" + update2kCount + " UPD60K:" + update60kCount);
                }
                
                // Sleep until next second
                if (elapsed < 1000) {
                    try {
                        Thread.sleep(1000 - elapsed);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
        }
    }
}
