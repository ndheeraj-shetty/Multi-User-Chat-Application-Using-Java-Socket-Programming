package chat;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * ChatServer - Entry point for the server.
 *
 * Abstraction    : implements Broadcastable — callers (ClientHandler) interact
 *                  through the interface, unaware of underlying implementation.
 * Encapsulation  : port, clients list, and serverSocket are private.
 *
 * Run: java chat.ChatServer [port]
 */
public class ChatServer implements Broadcastable {

    private static final int DEFAULT_PORT = 12345;

    // Encapsulation: private fields
    private final int port;

    /**
     * Thread-safe list — no explicit synchronisation needed for iteration
     * or add/remove operations (CopyOnWriteArrayList copies the array on write).
     */
    private final List<ClientHandler> clients = new CopyOnWriteArrayList<>();

    private ServerSocket serverSocket;

    // ── Constructor ───────────────────────────────────────────────────────────

    public ChatServer(int port) {
        this.port = port;
    }

    // ── Core Server Logic ─────────────────────────────────────────────────────

    /**
     * Binds to the port and enters an infinite accept loop.
     * Each accepted connection spawns a dedicated ClientHandler thread.
     */
    public void start() {
        try {
            serverSocket = new ServerSocket(port);
        } catch (IOException e) {
            throw new ChatException(
                    "Cannot bind to port " + port + ". It may already be in use.", e);
        }

        System.out.println("╔══════════════════════════════════════╗");
        System.out.println("║   Multi-User Chat Server Started     ║");
        System.out.println("║   Listening on port: " + port + "           ║");
        System.out.println("╚══════════════════════════════════════╝");

        while (true) {
            try {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket, this);
                clients.add(handler);
                handler.start(); // Inheritance: Thread.start() → runs handler.run()
            } catch (IOException e) {
                if (serverSocket.isClosed()) break;
                System.err.println("[SERVER] Error accepting connection: " + e.getMessage());
            }
        }
    }

    // ── Broadcastable Implementation ──────────────────────────────────────────

    /**
     * Sends a message to every currently connected client.
     * CopyOnWriteArrayList makes iteration safe even if a client
     * disconnects mid-broadcast.
     */
    @Override
    public void broadcast(String message) {
        for (ClientHandler client : clients) {
            client.sendMessage(message);
        }
    }

    /**
     * Removes a ClientHandler from the active client list on disconnect.
     */
    @Override
    public void removeClient(ClientHandler client) {
        clients.remove(client);
        System.out.println("[SERVER] Active connections: " + clients.size());
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    /**
     * Checks whether a username is already taken by an active session.
     * Called during handshake to prevent duplicates (throws ChatException if taken).
     */
    public boolean isUsernameTaken(String username) {
        return clients.stream()
                .anyMatch(c -> username.equalsIgnoreCase(c.getUsername()));
    }

    // ── Entry Point ───────────────────────────────────────────────────────────

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("Invalid port argument. Using default: " + DEFAULT_PORT);
            }
        }
        new ChatServer(port).start();
    }
}
