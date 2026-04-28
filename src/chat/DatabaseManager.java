package chat;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * DatabaseManager — Singleton JDBC layer for the chat application.
 *
 * Encapsulation : All fields private; access via public methods only.
 * Thread Safety : Methods are synchronized where needed for concurrent access.
 *
 * Uses H2 embedded database by default (zero-config).
 * To switch to MySQL, change JDBC_URL and add the MySQL JDBC driver to lib/.
 */
public class DatabaseManager {

    // ── H2 Embedded (change these for MySQL) ─────────────────────────────────
    private static final String JDBC_URL  = "jdbc:h2:./chatapp;DB_CLOSE_DELAY=-1";
    private static final String JDBC_USER = "sa";
    private static final String JDBC_PASS = "";

    // Singleton instance
    private static DatabaseManager instance;
    private Connection connection;

    // ── Constructor (private — Singleton pattern) ────────────────────────────

    private DatabaseManager() {
        try {
            Class.forName("org.h2.Driver");
            connection = DriverManager.getConnection(JDBC_URL, JDBC_USER, JDBC_PASS);
            connection.setAutoCommit(true);
            System.out.println("[DB] Connected to H2 database.");
        } catch (ClassNotFoundException e) {
            throw new ChatException("H2 JDBC driver not found. Ensure h2-*.jar is in lib/.", e);
        } catch (SQLException e) {
            throw new ChatException("Failed to connect to database.", e);
        }
    }

    /**
     * Returns the singleton instance, creating it if necessary.
     */
    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager();
        }
        return instance;
    }

    // ── Schema Initialisation ────────────────────────────────────────────────

    /**
     * Creates tables if they don't exist and inserts default chat rooms.
     */
    public void initializeDatabase() {
        try (Statement stmt = connection.createStatement()) {

            // Chat Rooms table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS chat_rooms (
                    id          INT AUTO_INCREMENT PRIMARY KEY,
                    room_name   VARCHAR(100) UNIQUE NOT NULL,
                    created_by  INT          DEFAULT NULL,
                    created_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
                )
            """);

            // Users table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS users (
                    id            INT AUTO_INCREMENT PRIMARY KEY,
                    username      VARCHAR(50) UNIQUE NOT NULL,
                    password_hash VARCHAR(255)       NOT NULL,
                    email         VARCHAR(100)       DEFAULT NULL,
                    created_at    TIMESTAMP          DEFAULT CURRENT_TIMESTAMP,
                    last_login    TIMESTAMP          DEFAULT NULL,
                    is_online     BOOLEAN            DEFAULT FALSE
                )
            """);

            // Messages table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS messages (
                    id        INT AUTO_INCREMENT PRIMARY KEY,
                    sender_id INT  NOT NULL,
                    content   TEXT NOT NULL,
                    room_id   INT  DEFAULT 1,
                    sent_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (sender_id) REFERENCES users(id),
                    FOREIGN KEY (room_id)   REFERENCES chat_rooms(id)
                )
            """);

            // Insert default rooms (ignore if they already exist)
            insertDefaultRoom("General");
            insertDefaultRoom("Random");
            insertDefaultRoom("Tech Talk");

            System.out.println("[DB] Database tables initialised.");
        } catch (SQLException e) {
            throw new ChatException("Failed to initialise database schema.", e);
        }
    }

    private void insertDefaultRoom(String roomName) {
        String sql = "MERGE INTO chat_rooms (room_name) KEY(room_name) VALUES (?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, roomName);
            ps.executeUpdate();
        } catch (SQLException ignored) {
            // Room may already exist — safe to ignore
        }
    }

    // ── User Operations ──────────────────────────────────────────────────────

    /**
     * Registers a new user. Returns the generated user ID, or -1 on failure.
     */
    public synchronized int registerUser(String username, String password) {
        if (isUsernameTaken(username)) return -1;

        String sql = "INSERT INTO users (username, password_hash) VALUES (?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, PasswordUtil.hashPassword(password));
            ps.executeUpdate();

            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) return keys.getInt(1);
        } catch (SQLException e) {
            System.err.println("[DB] Registration failed: " + e.getMessage());
        }
        return -1;
    }

    /**
     * Authenticates a user. Returns the user ID if valid, or -1 if invalid.
     */
    public synchronized int authenticateUser(String username, String password) {
        String sql = "SELECT id, password_hash FROM users WHERE username = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, username);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String storedHash = rs.getString("password_hash");
                if (PasswordUtil.verifyPassword(password, storedHash)) {
                    int userId = rs.getInt("id");
                    updateLastLogin(userId);
                    return userId;
                }
            }
        } catch (SQLException e) {
            System.err.println("[DB] Authentication error: " + e.getMessage());
        }
        return -1;
    }

    /**
     * Checks whether a username is already registered.
     */
    public boolean isUsernameTaken(String username) {
        String sql = "SELECT COUNT(*) FROM users WHERE username = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, username);
            ResultSet rs = ps.executeQuery();
            return rs.next() && rs.getInt(1) > 0;
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * Updates the last_login timestamp for a user.
     */
    private void updateLastLogin(int userId) {
        String sql = "UPDATE users SET last_login = CURRENT_TIMESTAMP WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    /**
     * Sets a user's online status.
     */
    public synchronized void setUserOnline(int userId, boolean online) {
        String sql = "UPDATE users SET is_online = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setBoolean(1, online);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    /**
     * Returns the username for a given user ID.
     */
    public String getUsernameById(int userId) {
        String sql = "SELECT username FROM users WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getString("username");
        } catch (SQLException ignored) {}
        return null;
    }

    // ── Message Operations ───────────────────────────────────────────────────

    /**
     * Saves a message to the database and returns the generated message ID.
     */
    public synchronized int saveMessage(int senderId, String content, int roomId) {
        String sql = "INSERT INTO messages (sender_id, content, room_id) VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, senderId);
            ps.setString(2, content);
            ps.setInt(3, roomId);
            ps.executeUpdate();

            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) return keys.getInt(1);
        } catch (SQLException e) {
            System.err.println("[DB] Failed to save message: " + e.getMessage());
        }
        return -1;
    }

    /**
     * Retrieves the last N messages for a given room.
     * Returns a list of String arrays: [sender, content, timestamp].
     */
    public List<String[]> getMessageHistory(int roomId, int limit) {
        List<String[]> messages = new ArrayList<>();
        String sql = """
            SELECT u.username, m.content, m.sent_at
            FROM messages m
            JOIN users u ON m.sender_id = u.id
            WHERE m.room_id = ?
            ORDER BY m.sent_at DESC
            LIMIT ?
        """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, roomId);
            ps.setInt(2, limit);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                messages.add(0, new String[]{
                    rs.getString("username"),
                    rs.getString("content"),
                    rs.getTimestamp("sent_at").toString()
                });
            }
        } catch (SQLException e) {
            System.err.println("[DB] Failed to load history: " + e.getMessage());
        }
        return messages;
    }

    // ── Chat Room Operations ─────────────────────────────────────────────────

    /**
     * Returns all chat rooms as a list of [id, name] pairs.
     */
    public List<String[]> getChatRooms() {
        List<String[]> rooms = new ArrayList<>();
        String sql = "SELECT id, room_name FROM chat_rooms ORDER BY id";
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                rooms.add(new String[]{
                    String.valueOf(rs.getInt("id")),
                    rs.getString("room_name")
                });
            }
        } catch (SQLException e) {
            System.err.println("[DB] Failed to load rooms: " + e.getMessage());
        }
        return rooms;
    }

    /**
     * Creates a new chat room. Returns the room ID, or -1 on failure.
     */
    public synchronized int createRoom(String roomName, int createdBy) {
        String sql = "INSERT INTO chat_rooms (room_name, created_by) VALUES (?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, roomName);
            ps.setInt(2, createdBy);
            ps.executeUpdate();

            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) return keys.getInt(1);
        } catch (SQLException e) {
            System.err.println("[DB] Failed to create room: " + e.getMessage());
        }
        return -1;
    }

    /**
     * Gets a room ID by its name.
     */
    public int getRoomIdByName(String roomName) {
        String sql = "SELECT id FROM chat_rooms WHERE room_name = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, roomName);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt("id");
        } catch (SQLException ignored) {}
        return -1;
    }

    // ── Cleanup ──────────────────────────────────────────────────────────────

    /**
     * Sets all users to offline (used on server shutdown).
     */
    public void resetAllOnlineStatus() {
        try (Statement stmt = connection.createStatement()) {
            stmt.executeUpdate("UPDATE users SET is_online = FALSE");
        } catch (SQLException ignored) {}
    }

    /**
     * Closes the database connection.
     */
    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
                System.out.println("[DB] Database connection closed.");
            }
        } catch (SQLException ignored) {}
    }
}
