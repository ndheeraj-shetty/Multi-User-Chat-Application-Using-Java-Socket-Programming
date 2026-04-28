package chat;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;
import org.json.JSONArray;
import org.json.JSONObject;

import java.net.InetSocketAddress;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * ChatWebSocketServer — WebSocket server for the web-based chat frontend.
 *
 * Inheritance   : extends WebSocketServer (from Java-WebSocket library).
 * Polymorphism  : overrides onOpen, onClose, onMessage, onError, onStart.
 * Encapsulation : all session maps and database access are private.
 * Multithreading: Java-WebSocket handles each connection in its own thread.
 *
 * JSON Protocol:
 *   Client → Server: { "type": "login"|"register"|"message"|"get_history"|"get_rooms"|"typing", ... }
 *   Server → Client: { "type": "login_success"|"message"|"user_joined"|"online_users"|..., ... }
 */
public class ChatWebSocketServer extends WebSocketServer {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    // Maps WebSocket connection → authenticated user info
    private final Map<WebSocket, Integer>  connToUserId   = new ConcurrentHashMap<>();
    private final Map<WebSocket, String>   connToUsername  = new ConcurrentHashMap<>();
    private final Map<WebSocket, String>   connToRoom      = new ConcurrentHashMap<>();

    // Track online usernames (thread-safe)
    private final List<String> onlineUsers = new CopyOnWriteArrayList<>();

    private final DatabaseManager db;

    // ── Constructor ──────────────────────────────────────────────────────────

    public ChatWebSocketServer(int port) {
        super(new InetSocketAddress(port));
        this.db = DatabaseManager.getInstance();
        this.setReuseAddr(true);
    }

    // ── WebSocket Lifecycle (Polymorphism) ────────────────────────────────────

    @Override
    public void onStart() {
        System.out.println("╔══════════════════════════════════════╗");
        System.out.println("║   WebSocket Server Started           ║");
        System.out.println("║   Listening on port: " + getPort() + "            ║");
        System.out.println("╚══════════════════════════════════════╝");
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        System.out.println("[WS] New connection from: " + conn.getRemoteSocketAddress());
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        handleDisconnect(conn);
    }

    @Override
    public void onError(WebSocket conn, Exception ex) {
        System.err.println("[WS] Error: " + ex.getMessage());
        if (conn != null) {
            handleDisconnect(conn);
        }
    }

    @Override
    public void onMessage(WebSocket conn, String rawMessage) {
        try {
            JSONObject msg = new JSONObject(rawMessage);
            String type = msg.optString("type", "");

            switch (type) {
                case "register" -> handleRegister(conn, msg);
                case "login"    -> handleLogin(conn, msg);
                case "message"  -> handleChatMessage(conn, msg);
                case "get_history" -> handleGetHistory(conn, msg);
                case "get_rooms"   -> handleGetRooms(conn);
                case "join_room"   -> handleJoinRoom(conn, msg);
                case "typing"      -> handleTyping(conn, msg);
                case "create_room" -> handleCreateRoom(conn, msg);
                default -> sendError(conn, "Unknown message type: " + type);
            }
        } catch (Exception e) {
            System.err.println("[WS] Failed to parse message: " + e.getMessage());
            sendError(conn, "Invalid message format.");
        }
    }

    // ── Handler Methods ──────────────────────────────────────────────────────

    private void handleRegister(WebSocket conn, JSONObject msg) {
        String username = msg.optString("username", "").trim();
        String password = msg.optString("password", "").trim();

        if (username.isEmpty() || password.isEmpty()) {
            sendError(conn, "Username and password are required.");
            return;
        }
        if (username.length() < 3) {
            sendError(conn, "Username must be at least 3 characters.");
            return;
        }
        if (password.length() < 4) {
            sendError(conn, "Password must be at least 4 characters.");
            return;
        }

        int userId = db.registerUser(username, password);
        if (userId == -1) {
            conn.send(new JSONObject()
                .put("type", "register_error")
                .put("message", "Username '" + username + "' is already taken.")
                .toString());
            return;
        }

        conn.send(new JSONObject()
            .put("type", "register_success")
            .put("message", "Registration successful! You can now log in.")
            .toString());

        System.out.println("[WS] User registered: " + username + " (id=" + userId + ")");
    }

    private void handleLogin(WebSocket conn, JSONObject msg) {
        String username = msg.optString("username", "").trim();
        String password = msg.optString("password", "").trim();

        if (username.isEmpty() || password.isEmpty()) {
            sendError(conn, "Username and password are required.");
            return;
        }

        // Check if already logged in from another connection
        if (onlineUsers.contains(username)) {
            conn.send(new JSONObject()
                .put("type", "login_error")
                .put("message", "User '" + username + "' is already logged in elsewhere.")
                .toString());
            return;
        }

        int userId = db.authenticateUser(username, password);
        if (userId == -1) {
            conn.send(new JSONObject()
                .put("type", "login_error")
                .put("message", "Invalid username or password.")
                .toString());
            return;
        }

        // Register the session
        connToUserId.put(conn, userId);
        connToUsername.put(conn, username);
        connToRoom.put(conn, "General");
        onlineUsers.add(username);

        db.setUserOnline(userId, true);

        // Send login success
        conn.send(new JSONObject()
            .put("type", "login_success")
            .put("username", username)
            .put("userId", userId)
            .toString());

        // Send room list
        handleGetRooms(conn);

        // Send message history for default room
        sendHistory(conn, "General");

        // Broadcast user joined
        broadcastToRoom("General", new JSONObject()
            .put("type", "system")
            .put("message", username + " has joined the chat.")
            .toString(), null);

        // Broadcast updated online users list
        broadcastOnlineUsers();

        System.out.println("[WS] User logged in: " + username + " (id=" + userId + ")");
    }

    private void handleChatMessage(WebSocket conn, JSONObject msg) {
        if (!isAuthenticated(conn)) {
            sendError(conn, "You must be logged in to send messages.");
            return;
        }

        String content = msg.optString("content", "").trim();
        String room = connToRoom.getOrDefault(conn, "General");

        if (content.isEmpty()) {
            sendError(conn, "Cannot send an empty message.");
            return;
        }

        int userId = connToUserId.get(conn);
        String username = connToUsername.get(conn);
        int roomId = db.getRoomIdByName(room);

        // Save to database (JDBC)
        db.saveMessage(userId, content, roomId > 0 ? roomId : 1);

        String timestamp = LocalDateTime.now().format(TIME_FMT);

        // Broadcast message to all users in the same room
        JSONObject outMsg = new JSONObject()
            .put("type", "message")
            .put("sender", username)
            .put("content", content)
            .put("room", room)
            .put("timestamp", timestamp);

        broadcastToRoom(room, outMsg.toString(), null);

        System.out.println("[" + timestamp + "] " + username + " → " + room + ": " + content);
    }

    private void handleGetHistory(WebSocket conn, JSONObject msg) {
        if (!isAuthenticated(conn)) return;
        String room = msg.optString("room", "General");
        sendHistory(conn, room);
    }

    private void sendHistory(WebSocket conn, String roomName) {
        int roomId = db.getRoomIdByName(roomName);
        if (roomId == -1) return;

        List<String[]> history = db.getMessageHistory(roomId, 50);
        JSONArray arr = new JSONArray();
        for (String[] m : history) {
            arr.put(new JSONObject()
                .put("sender", m[0])
                .put("content", m[1])
                .put("timestamp", m[2]));
        }

        conn.send(new JSONObject()
            .put("type", "history")
            .put("room", roomName)
            .put("messages", arr)
            .toString());
    }

    private void handleGetRooms(WebSocket conn) {
        List<String[]> rooms = db.getChatRooms();
        JSONArray arr = new JSONArray();
        for (String[] r : rooms) {
            arr.put(new JSONObject()
                .put("id", Integer.parseInt(r[0]))
                .put("name", r[1]));
        }
        conn.send(new JSONObject()
            .put("type", "room_list")
            .put("rooms", arr)
            .toString());
    }

    private void handleJoinRoom(WebSocket conn, JSONObject msg) {
        if (!isAuthenticated(conn)) return;

        String room = msg.optString("room", "General");
        String username = connToUsername.get(conn);
        String oldRoom = connToRoom.put(conn, room);

        // Notify old room
        if (oldRoom != null && !oldRoom.equals(room)) {
            broadcastToRoom(oldRoom, new JSONObject()
                .put("type", "system")
                .put("message", username + " left the room.")
                .toString(), null);
        }

        // Notify new room
        broadcastToRoom(room, new JSONObject()
            .put("type", "system")
            .put("message", username + " joined the room.")
            .toString(), conn);

        // Send history for the new room
        sendHistory(conn, room);
    }

    private void handleTyping(WebSocket conn, JSONObject msg) {
        if (!isAuthenticated(conn)) return;
        String username = connToUsername.get(conn);
        String room = connToRoom.getOrDefault(conn, "General");

        broadcastToRoom(room, new JSONObject()
            .put("type", "typing")
            .put("username", username)
            .put("room", room)
            .toString(), conn);
    }

    private void handleCreateRoom(WebSocket conn, JSONObject msg) {
        if (!isAuthenticated(conn)) return;

        String roomName = msg.optString("room_name", "").trim();
        if (roomName.isEmpty() || roomName.length() > 50) {
            sendError(conn, "Room name must be 1–50 characters.");
            return;
        }

        int userId = connToUserId.get(conn);
        int roomId = db.createRoom(roomName, userId);

        if (roomId == -1) {
            sendError(conn, "Room '" + roomName + "' already exists.");
            return;
        }

        // Broadcast updated room list to ALL connected users
        for (WebSocket c : connToUsername.keySet()) {
            if (c.isOpen()) handleGetRooms(c);
        }

        System.out.println("[WS] Room created: " + roomName + " by " + connToUsername.get(conn));
    }

    // ── Broadcast Helpers ────────────────────────────────────────────────────

    /**
     * Sends a message to all authenticated users currently in the specified room.
     * If 'exclude' is non-null, that connection is skipped.
     */
    private void broadcastToRoom(String room, String message, WebSocket exclude) {
        for (Map.Entry<WebSocket, String> entry : connToRoom.entrySet()) {
            WebSocket c = entry.getKey();
            if (c.isOpen() && entry.getValue().equals(room) && !c.equals(exclude)) {
                c.send(message);
            }
        }
    }

    /**
     * Broadcasts the current online users list to all connected users.
     */
    private void broadcastOnlineUsers() {
        JSONArray arr = new JSONArray(onlineUsers);
        String payload = new JSONObject()
            .put("type", "online_users")
            .put("users", arr)
            .toString();

        for (WebSocket c : connToUsername.keySet()) {
            if (c.isOpen()) c.send(payload);
        }
    }

    // ── Disconnect ───────────────────────────────────────────────────────────

    private void handleDisconnect(WebSocket conn) {
        String username = connToUsername.remove(conn);
        Integer userId = connToUserId.remove(conn);
        String room = connToRoom.remove(conn);

        if (username != null) {
            onlineUsers.remove(username);
            if (userId != null) db.setUserOnline(userId, false);

            // Broadcast to room
            if (room != null) {
                broadcastToRoom(room, new JSONObject()
                    .put("type", "system")
                    .put("message", username + " has left the chat.")
                    .toString(), null);
            }

            broadcastOnlineUsers();
            System.out.println("[WS] User disconnected: " + username);
        }
    }

    // ── Utilities ────────────────────────────────────────────────────────────

    private boolean isAuthenticated(WebSocket conn) {
        return connToUserId.containsKey(conn);
    }

    private void sendError(WebSocket conn, String message) {
        conn.send(new JSONObject()
            .put("type", "error")
            .put("message", message)
            .toString());
    }

}
