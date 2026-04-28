package chat;

/**
 * ChatException - Custom Exception Class
 * Handles application-level errors more expressively than generic IOException.
 * Thrown for: duplicate usernames, empty messages, port binding failures.
 */
public class ChatException extends RuntimeException {

    public ChatException(String message) {
        super(message);
    }

    public ChatException(String message, Throwable cause) {
        super(message, cause);
    }
}
