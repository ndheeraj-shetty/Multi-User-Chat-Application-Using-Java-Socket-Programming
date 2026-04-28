# Multi-User Chat Application
### Java-Based TCP Client–Server System | OOP Java Project | SIT Pune

---

## 1. Folder Structure

```
MultiUserChat/
├── src/
│   └── chat/
│       ├── Broadcastable.java      ← Interface (Abstraction)
│       ├── ChatException.java      ← Custom Exception
│       ├── Message.java            ← Data Transfer Object (Encapsulation)
│       ├── UserSession.java        ← Session Metadata (Encapsulation)
│       ├── ClientHandler.java      ← Per-Client Thread (Inheritance + Polymorphism)
│       ├── ChatServer.java         ← Server Entry Point (implements Broadcastable)
│       └── ChatClient.java         ← Client Application (dual-threaded)
└── out/                            ← Compiled .class files (after javac)
    └── chat/
        └── *.class
```

---

## 2. How to Compile

Make sure Java 17+ is installed (`java --version`).

```bash
# From the MultiUserChat/ root directory:
mkdir -p out
javac -d out src/chat/*.java
```

---

## 3. How to Run

### Step 1 — Start the Server
Open a terminal:
```bash
java -cp out chat.ChatServer
# Or with a custom port:
java -cp out chat.ChatServer 9090
```
Server output:
```
╔══════════════════════════════════════╗
║   Multi-User Chat Server Started     ║
║   Listening on port: 12345           ║
╚══════════════════════════════════════╝
```

### Step 2 — Start Client 1 (new terminal)
```bash
java -cp out chat.ChatClient
# Or connect to a remote host/port:
java -cp out chat.ChatClient 192.168.1.10 12345
```

### Step 3 — Start Client 2 (another terminal)
```bash
java -cp out chat.ChatClient
```

### Step 4 — Chat!
- Type any message and press Enter to broadcast to all connected users.
- Type `/quit` to disconnect gracefully.

---

## 4. Sample Session Output

### Server Terminal
```
╔══════════════════════════════════════╗
║   Multi-User Chat Server Started     ║
║   Listening on port: 12345           ║
╚══════════════════════════════════════╝
[SERVER] Alice joined from 127.0.0.1
[SERVER] Active connections: 1
[SERVER] Bob joined from 127.0.0.1
[SERVER] Active connections: 2
[14:35] Alice: Hey everyone!
[14:35] Bob: Hi Alice, how are you?
[SERVER] Alice disconnected.
[SERVER] Active connections: 1
```

### Client 1 Terminal (Alice)
```
[CLIENT] Connected to localhost:12345
Enter your username:
Alice
[SERVER] Welcome, Alice! You are now connected.
[SERVER] Bob has joined the chat.
Hey everyone!
[14:35] Alice: Hey everyone!
[14:35] Bob: Hi Alice, how are you?
/quit
[CLIENT] Quitting...
[CLIENT] Connection closed.
```

### Client 2 Terminal (Bob)
```
[CLIENT] Connected to localhost:12345
Enter your username:
Bob
[SERVER] Welcome, Bob! You are now connected.
[14:35] Alice: Hey everyone!
Hi Alice, how are you?
[14:35] Bob: Hi Alice, how are you?
[SERVER] Alice has left the chat.
```

### Duplicate Username Attempt
```
Enter your username:
Alice
[SERVER] Username 'Alice' is already taken. Disconnecting.
[CLIENT] Disconnected from server.
```

---

## 5. OOP Pillars in This Project

| Pillar        | Where Applied                                     |
|---------------|---------------------------------------------------|
| Encapsulation | `Message`, `UserSession`, `ClientHandler` — all fields private |
| Inheritance   | `ClientHandler extends Thread`                    |
| Polymorphism  | `ClientHandler` overrides `Thread.run()`          |
| Abstraction   | `Broadcastable` interface decouples broadcast logic |

---

## 6. Architecture Notes

- **Thread Safety**: `CopyOnWriteArrayList` in `ChatServer` allows safe concurrent iteration during broadcasts even as clients connect/disconnect.
- **Graceful Disconnect**: Detected by `readLine()` returning `null` (clean close).
- **Abrupt Disconnect**: Detected by `IOException` thrown on socket read.
- **ChatException**: Thrown for duplicate usernames, empty messages, and port binding failures.
- **Message Format**: `[HH:MM] username: message` — produced by `Message.toString()`.
