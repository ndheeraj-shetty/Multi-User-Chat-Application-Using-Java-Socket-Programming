package chat;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * UserSession - Stores per-client metadata.
 * Encapsulation: All fields are private with controlled access via getters/setters.
 */
public class UserSession {

    private final String username;
    private final String ipAddress;
    private final LocalDateTime connectedAt;
    private boolean active;

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public UserSession(String username, String ipAddress) {
        this.username    = username;
        this.ipAddress   = ipAddress;
        this.connectedAt = LocalDateTime.now();
        this.active      = true;
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public String getUsername() {
        return username;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public LocalDateTime getConnectedAt() {
        return connectedAt;
    }

    public boolean isActive() {
        return active;
    }

    // ── Setters ──────────────────────────────────────────────────────────────

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public String toString() {
        return "UserSession{username='" + username +
               "', ip='" + ipAddress +
               "', connectedAt=" + connectedAt.format(FORMATTER) +
               ", active=" + active + "}";
    }
}
