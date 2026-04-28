package chat;

/**
 * Broadcastable Interface
 * Abstraction: Defines the contract for broadcasting messages
 * and removing clients without exposing implementation details.
 */
public interface Broadcastable {

    /**
     * Broadcasts a message to all currently connected clients.
     * @param message The formatted message string to broadcast
     */
    void broadcast(String message);

    /**
     * Removes a disconnected client from the active session list.
     * @param client The ClientHandler to remove
     */
    void removeClient(ClientHandler client);
}
