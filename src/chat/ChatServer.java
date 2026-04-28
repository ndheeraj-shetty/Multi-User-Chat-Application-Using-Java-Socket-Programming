package chat;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ChatServer - Entry point for the server.
 *
 * Abstraction    : implements Broadcastable — callers (ClientHandler) interact
 *                  through the interface, unaware of underlying implementation.
 * Encapsulation  : port, clients list, and serverSocket are private.
 * Multithreading : Uses ExecutorService thread pool for connection handling
 *                  and starts both TCP + WebSocket servers.
 *
 * Run: java chat.ChatServer [tcpPort] [wsPort]
 */
public class ChatServer implements Broadcastable {

    private static final int DEFAULT_TCP_PORT = 12345;
    private static final int DEFAULT_WS_PORT  = 8080;

    // Encapsulation: private fields
    private final int tcpPort;
    private final int wsPort;

    /**
     * Thread-safe list — no explicit synchronisation needed for iteration
     * or add/remove operations (CopyOnWriteArrayList copies the array on write).
     */
    private final List<ClientHandler> clients = new CopyOnWriteArrayList<>();

    /**
     * Thread pool for handling client connections — provides better resource
     * management than creating raw threads.
     */
    private final ExecutorService threadPool = Executors.newCachedThreadPool();

    private ServerSocket serverSocket;

    // ── Constructor ───────────────────────────────────────────────────────────

    public ChatServer(int tcpPort, int wsPort) {
        this.tcpPort = tcpPort;
        this.wsPort  = wsPort;
    }

    // ── Core Server Logic ─────────────────────────────────────────────────────

    /**
     * Initialises the database, starts the WebSocket server on a separate thread,
     * then binds to the TCP port and enters an infinite accept loop.
     * Each accepted TCP connection is submitted to the thread pool.
     */
    public void start() {
        // ── 1. Initialise JDBC database ──────────────────────────────────
        DatabaseManager db = DatabaseManager.getInstance();
        db.initializeDatabase();
        db.resetAllOnlineStatus();

        // ── 2. Start WebSocket server (separate thread) ──────────────────
        ChatWebSocketServer wsServer = new ChatWebSocketServer(wsPort);
        Thread wsThread = new Thread(() -> {
            wsServer.start();
        }, "WebSocket-Server-Thread");
        wsThread.setDaemon(true);
        wsThread.start();

        // ── 3. Start TCP socket server ───────────────────────────────────
        try {
            serverSocket = new ServerSocket(tcpPort);
        } catch (IOException e) {
            throw new ChatException(
                    "Cannot bind to port " + tcpPort + ". It may already be in use.", e);
        }

        System.out.println("╔══════════════════════════════════════╗");
        System.out.println("║   Multi-User Chat Server Started     ║");
        System.out.println("║   TCP  port: " + tcpPort + "                    ║");
        System.out.println("║   WS   port: " + wsPort  + "                     ║");
        System.out.println("║   Frontend : Open frontend/index.html║");
        System.out.println("╚══════════════════════════════════════╝");

        // Graceful shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n[SERVER] Shutting down...");
            db.resetAllOnlineStatus();
            db.close();
            threadPool.shutdownNow();
            try { wsServer.stop(); } catch (Exception ignored) {}
        }));

        // Accept loop (TCP clients — backward compatible)
        while (true) {
            try {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket, this);
                clients.add(handler);
                // Multithreading: submit to thread pool instead of raw Thread.start()
                threadPool.submit(handler);
            } catch (IOException e) {
                if (serverSocket.isClosed()) break;
                System.err.println("[SERVER] Error accepting connection: " + e.getMessage());
            }
        }
    }

    // ── Broadcastable Implementation ──────────────────────────────────────────

    /**
     * Sends a message to every currently connected TCP client.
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
        System.out.println("[SERVER] Active TCP connections: " + clients.size());
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    /**
     * Checks whether a username is already taken by an active TCP session.
     * Called during handshake to prevent duplicates (throws ChatException if taken).
     */
    public boolean isUsernameTaken(String username) {
        return clients.stream()
                .anyMatch(c -> username.equalsIgnoreCase(c.getUsername()));
    }

    // ── Entry Point ───────────────────────────────────────────────────────────

    public static void main(String[] args) {
        int tcpPort = DEFAULT_TCP_PORT;
        int wsPort  = DEFAULT_WS_PORT;

        if (args.length > 0) {
            try { tcpPort = Integer.parseInt(args[0]); }
            catch (NumberFormatException e) {
                System.err.println("Invalid TCP port argument. Using default: " + DEFAULT_TCP_PORT);
            }
        }
        if (args.length > 1) {
            try { wsPort = Integer.parseInt(args[1]); }
            catch (NumberFormatException e) {
                System.err.println("Invalid WS port argument. Using default: " + DEFAULT_WS_PORT);
            }
        }

        new ChatServer(tcpPort, wsPort).start();
    }
}
