package chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

/**
 * ClientHandler - Manages one live client connection on its own thread.
 *
 * Inheritance   : extends Thread (inherits start, interrupt lifecycle methods).
 * Polymorphism  : overrides run() with custom per-client logic.
 * Encapsulation : socket, streams, and session are all private fields.
 */
public class ClientHandler extends Thread {

    private final Socket         socket;
    private final Broadcastable  server;       // Abstraction: coded to interface
    private final BufferedReader in;
    private final PrintWriter    out;
    private       UserSession    session;

    // ── Constructor ───────────────────────────────────────────────────────────

    public ClientHandler(Socket socket, Broadcastable server) throws IOException {
        this.socket = socket;
        this.server = server;
        // Encapsulation: I/O streams hidden within this class
        this.in  = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.out = new PrintWriter(socket.getOutputStream(), true);
    }

    // ── Polymorphism: overriding Thread.run() ─────────────────────────────────

    @Override
    public void run() {
        try {
            performHandshake();
            listenForMessages();
        } catch (IOException e) {
            // Abrupt disconnect: IOException signals the client dropped
            System.out.println("[SERVER] Connection lost for user: " +
                    (session != null ? session.getUsername() : "unknown"));
        } finally {
            disconnect();
        }
    }

    // ── Private Helpers ───────────────────────────────────────────────────────

    /**
     * Username handshake: reads the username, validates uniqueness,
     * then creates a UserSession for this client.
     */
    private void performHandshake() throws IOException {
        out.println("Enter your username:");
        String username = in.readLine();

        if (username == null || username.isBlank()) {
            throw new ChatException("Username cannot be empty.");
        }
        username = username.trim();

        // Duplicate username check handled by ChatServer via Broadcastable
        if (server instanceof ChatServer chatServer) {
            if (chatServer.isUsernameTaken(username)) {
                out.println("[SERVER] Username '" + username +
                        "' is already taken. Disconnecting.");
                throw new ChatException("Duplicate username: " + username);
            }
        }

        String ip = socket.getInetAddress().getHostAddress();
        this.session = new UserSession(username, ip);

        out.println("[SERVER] Welcome, " + username + "! You are now connected.");
        System.out.println("[SERVER] " + username + " joined from " + ip);
        server.broadcast("[SERVER] " + username + " has joined the chat.");
    }

    /**
     * Continuously reads incoming messages from this client
     * and broadcasts them to all other connected clients.
     */
    private void listenForMessages() throws IOException {
        String raw;
        while ((raw = in.readLine()) != null) {
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                out.println("[SERVER] Empty messages are not allowed.");
                continue;
            }
            // Build a Message DTO — validates content, attaches timestamp
            Message message = new Message(session.getUsername(), trimmed);
            System.out.println(message);          // server-side log
            server.broadcast(message.toString()); // relay to all clients
        }
    }

    /**
     * Sends a direct message to this client only (e.g., server notices).
     */
    public void sendMessage(String message) {
        out.println(message);
    }

    /**
     * Returns the username of this client's session.
     */
    public String getUsername() {
        return session != null ? session.getUsername() : null;
    }

    /**
     * Graceful (and abrupt) disconnect:
     * marks session inactive, removes handler from server list,
     * broadcasts departure, closes socket resources.
     */
    private void disconnect() {
        if (session != null) {
            session.setActive(false);
            String name = session.getUsername();
            server.removeClient(this);
            server.broadcast("[SERVER] " + name + " has left the chat.");
            System.out.println("[SERVER] " + name + " disconnected.");
        }
        try {
            if (!socket.isClosed()) socket.close();
        } catch (IOException ignored) {}
    }
}
