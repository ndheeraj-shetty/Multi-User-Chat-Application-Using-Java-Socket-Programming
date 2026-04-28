-- ============================================================
-- Multi-User Chat Application — Database Schema
-- Compatible with H2 (embedded) and MySQL
-- ============================================================

-- Chat Rooms
CREATE TABLE IF NOT EXISTS chat_rooms (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    room_name   VARCHAR(100) UNIQUE NOT NULL,
    created_by  INT          DEFAULT NULL,
    created_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

-- Users
CREATE TABLE IF NOT EXISTS users (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50) UNIQUE NOT NULL,
    password_hash VARCHAR(255)       NOT NULL,
    email         VARCHAR(100)       DEFAULT NULL,
    created_at    TIMESTAMP          DEFAULT CURRENT_TIMESTAMP,
    last_login    TIMESTAMP          DEFAULT NULL,
    is_online     BOOLEAN            DEFAULT FALSE
);

-- Messages
CREATE TABLE IF NOT EXISTS messages (
    id        INT AUTO_INCREMENT PRIMARY KEY,
    sender_id INT  NOT NULL,
    content   TEXT NOT NULL,
    room_id   INT  DEFAULT 1,
    sent_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (sender_id) REFERENCES users(id),
    FOREIGN KEY (room_id)   REFERENCES chat_rooms(id)
);

-- Default chat room
INSERT INTO chat_rooms (room_name) VALUES ('General');
INSERT INTO chat_rooms (room_name) VALUES ('Random');
INSERT INTO chat_rooms (room_name) VALUES ('Tech Talk');
