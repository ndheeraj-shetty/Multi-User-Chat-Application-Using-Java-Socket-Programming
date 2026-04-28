package chat;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Message - Data Transfer Object (DTO)
 * Encapsulation: All fields are private and accessed through public getter methods.
 * Encapsulates sender name, message content, and timestamp.
 */
public class Message {

    private final String sender;
    private final String content;
    private final LocalDateTime timestamp;

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("HH:mm");

    public Message(String sender, String content) {
        if (sender == null || sender.isBlank()) {
            throw new ChatException("Sender name cannot be null or empty.");
        }
        if (content == null || content.isBlank()) {
            throw new ChatException("Message content cannot be null or empty.");
        }
        this.sender    = sender.trim();
        this.content   = content.trim();
        this.timestamp = LocalDateTime.now();
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public String getSender() {
        return sender;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    /**
     * Returns the formatted message: [HH:MM] username: message
     */
    @Override
    public String toString() {
        return "[" + timestamp.format(FORMATTER) + "] " + sender + ": " + content;
    }
}
