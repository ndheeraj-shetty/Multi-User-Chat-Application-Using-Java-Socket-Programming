package chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

/**
 * ChatClient - Console-based client application.
 *
 * Two threads run simultaneously:
 *   1. Listener Thread  — reads incoming server messages and prints them.
 *   2. Main Thread      — reads keyboard input and sends messages to server.
 *
 * Run: java chat.ChatClient [host] [port]
 */
public class ChatClient {

    private static final String DEFAULT_HOST = "localhost";
    private static final int    DEFAULT_PORT = 12345;

    // Encapsulation: private fields
    private final String host;
    private final int    port;
    private       Socket socket;
    private       PrintWriter    out;
    private       BufferedReader in;

    // ── Constructor ───────────────────────────────────────────────────────────

    public ChatClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    // ── Connection ────────────────────────────────────────────────────────────

    public void connect() throws IOException {
        socket = new Socket(host, port);
        out = new PrintWriter(socket.getOutputStream(), true);
        in  = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        System.out.println("[CLIENT] Connected to " + host + ":" + port);
    }

    // ── Message I/O ───────────────────────────────────────────────────────────

    public void sendMessage(String message) {
        out.println(message);
    }

    public void listenForMessages() {
        // Listener Thread: reads all messages arriving from the server
        Thread listenerThread = new Thread(() -> {
            try {
                String serverMessage;
                while ((serverMessage = in.readLine()) != null) {
                    System.out.println(serverMessage);
                }
            } catch (IOException e) {
                System.out.println("[CLIENT] Disconnected from server.");
            }
        });
        listenerThread.setDaemon(true); // dies automatically when main thread exits
        listenerThread.start();
    }

    public void disconnect() {
        try {
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException ignored) {}
        System.out.println("[CLIENT] Connection closed.");
    }

    // ── Entry Point ───────────────────────────────────────────────────────────

    public static void main(String[] args) {
        String host = DEFAULT_HOST;
        int    port = DEFAULT_PORT;

        if (args.length >= 1) host = args[0];
        if (args.length >= 2) {
            try {
                port = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                System.err.println("Invalid port. Using default: " + DEFAULT_PORT);
            }
        }

        ChatClient client = new ChatClient(host, port);

        try {
            client.connect();

            // Start the background listener thread (Thread 1)
            client.listenForMessages();

            // Main thread handles keyboard input (Thread 2)
            Scanner scanner = new Scanner(System.in);
            while (scanner.hasNextLine()) {
                String input = scanner.nextLine().trim();
                if (input.equalsIgnoreCase("/quit")) {
                    System.out.println("[CLIENT] Quitting...");
                    break;
                }
                if (!input.isEmpty()) {
                    client.sendMessage(input);
                } else {
                    System.out.println("[CLIENT] Cannot send an empty message.");
                }
            }

        } catch (IOException e) {
            System.err.println("[CLIENT] Could not connect: " + e.getMessage());
        } finally {
            client.disconnect();
        }
    }
}
