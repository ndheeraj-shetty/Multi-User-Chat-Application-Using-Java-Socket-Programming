/* ═══════════════════════════════════════════════════════════
   NexusChat — Frontend Application Logic
   WebSocket client, auth flow, real-time messaging
   ═══════════════════════════════════════════════════════════ */

const WS_URL = 'ws://localhost:8080';
let ws = null;
let currentUser = null;
let currentUserId = null;
let currentRoom = 'General';
let typingTimeout = null;
const avatarColors = ['#6c5ce7','#a855f7','#e17055','#00b894','#0984e3','#fdcb6e','#d63031','#00cec9','#e84393','#2d3436'];

// ─── DOM Elements ────────────────────────────────────────
const $ = id => document.getElementById(id);
const authScreen = $('auth-screen');
const chatScreen = $('chat-screen');
const loginForm = $('login-form');
const registerForm = $('register-form');
const authMsg = $('auth-message');
const msgContainer = $('messages-scroll');
const msgInput = $('message-input');
const roomList = $('room-list');
const userList = $('user-list');
const onlineCount = $('online-count');
const typingIndicator = $('typing-indicator');
const typingText = $('typing-text');
const connStatus = $('connection-status');
const welcomeMsg = $('welcome-message');

// ─── Auth Tab Switching ──────────────────────────────────
function switchAuthTab(tab) {
    const indicator = $('tab-indicator');
    if (tab === 'login') {
        $('tab-login').classList.add('active');
        $('tab-register').classList.remove('active');
        loginForm.classList.add('active');
        registerForm.classList.remove('active');
        indicator.classList.remove('right');
    } else {
        $('tab-register').classList.add('active');
        $('tab-login').classList.remove('active');
        registerForm.classList.add('active');
        loginForm.classList.remove('active');
        indicator.classList.add('right');
    }
    hideAuthMessage();
}

function showAuthMessage(msg, type) {
    authMsg.textContent = msg;
    authMsg.className = 'auth-message ' + type;
}
function hideAuthMessage() {
    authMsg.className = 'auth-message';
    authMsg.textContent = '';
}

// ─── WebSocket Connection ────────────────────────────────
function connectWebSocket() {
    ws = new WebSocket(WS_URL);

    ws.onopen = () => {
        console.log('[WS] Connected');
        updateConnectionStatus(true);
    };

    ws.onclose = () => {
        console.log('[WS] Disconnected');
        updateConnectionStatus(false);
        setTimeout(() => { if (currentUser) connectWebSocket(); }, 3000);
    };

    ws.onerror = (e) => {
        console.error('[WS] Error:', e);
        showAuthMessage('Cannot connect to server. Make sure the server is running.', 'error');
    };

    ws.onmessage = (event) => {
        try {
            const data = JSON.parse(event.data);
            handleServerMessage(data);
        } catch (e) {
            console.error('[WS] Parse error:', e);
        }
    };
}

function updateConnectionStatus(connected) {
    if (connected) {
        connStatus.classList.remove('disconnected');
        connStatus.querySelector('.status-text').textContent = 'Connected';
    } else {
        connStatus.classList.add('disconnected');
        connStatus.querySelector('.status-text').textContent = 'Reconnecting...';
    }
}

// ─── Server Message Handler ──────────────────────────────
function handleServerMessage(data) {
    switch (data.type) {
        case 'login_success':
            currentUser = data.username;
            currentUserId = data.userId;
            showChatScreen();
            break;
        case 'login_error':
            showAuthMessage(data.message, 'error');
            break;
        case 'register_success':
            showAuthMessage(data.message, 'success');
            setTimeout(() => switchAuthTab('login'), 1500);
            break;
        case 'register_error':
            showAuthMessage(data.message, 'error');
            break;
        case 'message':
            appendMessage(data);
            break;
        case 'system':
            appendSystemMessage(data.message);
            break;
        case 'online_users':
            updateOnlineUsers(data.users);
            break;
        case 'room_list':
            updateRoomList(data.rooms);
            break;
        case 'history':
            loadHistory(data);
            break;
        case 'typing':
            showTypingIndicator(data.username);
            break;
        case 'error':
            console.warn('[Server Error]', data.message);
            break;
    }
}

// ─── Auth Handlers ───────────────────────────────────────
function handleLogin(e) {
    e.preventDefault();
    const username = $('login-username').value.trim();
    const password = $('login-password').value;
    if (!username || !password) return;

    if (!ws || ws.readyState !== WebSocket.OPEN) {
        connectWebSocket();
        setTimeout(() => {
            if (ws && ws.readyState === WebSocket.OPEN) {
                ws.send(JSON.stringify({ type: 'login', username, password }));
            } else {
                showAuthMessage('Cannot connect to server. Is it running?', 'error');
            }
        }, 1000);
        return;
    }
    ws.send(JSON.stringify({ type: 'login', username, password }));
}

function handleRegister(e) {
    e.preventDefault();
    const username = $('reg-username').value.trim();
    const password = $('reg-password').value;
    const confirm = $('reg-confirm').value;

    if (password !== confirm) {
        showAuthMessage('Passwords do not match.', 'error');
        return;
    }

    if (!ws || ws.readyState !== WebSocket.OPEN) {
        connectWebSocket();
        setTimeout(() => {
            if (ws && ws.readyState === WebSocket.OPEN) {
                ws.send(JSON.stringify({ type: 'register', username, password }));
            } else {
                showAuthMessage('Cannot connect to server. Is it running?', 'error');
            }
        }, 1000);
        return;
    }
    ws.send(JSON.stringify({ type: 'register', username, password }));
}

function handleLogout() {
    currentUser = null;
    currentUserId = null;
    if (ws) ws.close();
    showAuthScreen();
}

// ─── Screen Transitions ─────────────────────────────────
function showChatScreen() {
    authScreen.classList.remove('active');
    chatScreen.classList.add('active');
    $('user-display-name').textContent = currentUser;
    $('user-avatar').textContent = currentUser.charAt(0).toUpperCase();
    msgInput.focus();
}

function showAuthScreen() {
    chatScreen.classList.remove('active');
    authScreen.classList.add('active');
    msgContainer.innerHTML = '';
    $('login-username').value = '';
    $('login-password').value = '';
}

// ─── Messages ────────────────────────────────────────────
function appendMessage(data) {
    if (welcomeMsg) welcomeMsg.style.display = 'none';

    const isSelf = data.sender === currentUser;
    const div = document.createElement('div');
    div.className = 'message' + (isSelf ? ' self' : '');

    const color = getAvatarColor(data.sender);
    const initial = data.sender.charAt(0).toUpperCase();
    const time = data.timestamp ? formatTime(data.timestamp) : '';

    div.innerHTML = `
        <div class="msg-avatar" style="background:${color}">${initial}</div>
        <div class="msg-body">
            <div class="msg-header">
                <span class="msg-sender">${escapeHtml(data.sender)}</span>
                <span class="msg-time">${time}</span>
            </div>
            <div class="msg-content">${escapeHtml(data.content)}</div>
        </div>
    `;
    msgContainer.appendChild(div);
    scrollToBottom();
}

function appendSystemMessage(text) {
    const div = document.createElement('div');
    div.className = 'system-message';
    div.innerHTML = `<span>${escapeHtml(text)}</span>`;
    msgContainer.appendChild(div);
    scrollToBottom();
}

function loadHistory(data) {
    // Clear existing messages
    msgContainer.innerHTML = '';
    if (welcomeMsg) {
        const clone = welcomeMsg.cloneNode(true);
        clone.querySelector('h3 span').textContent = '# ' + data.room;
        msgContainer.appendChild(clone);
    }

    if (data.messages && data.messages.length > 0) {
        if (welcomeMsg) welcomeMsg.style.display = 'none';
        data.messages.forEach(m => appendMessage(m));
    }
}

// ─── Room Management ─────────────────────────────────────
function updateRoomList(rooms) {
    roomList.innerHTML = '';
    rooms.forEach(r => {
        const li = document.createElement('li');
        li.className = r.name === currentRoom ? 'active' : '';
        li.innerHTML = `<span class="room-hash">#</span> ${escapeHtml(r.name)}`;
        li.onclick = () => joinRoom(r.name);
        roomList.appendChild(li);
    });
}

function joinRoom(roomName) {
    if (roomName === currentRoom) return;
    currentRoom = roomName;
    ws.send(JSON.stringify({ type: 'join_room', room: roomName }));
    $('current-room-name').textContent = '# ' + roomName;

    // Update active state
    document.querySelectorAll('.room-list li').forEach(li => {
        li.classList.toggle('active', li.textContent.trim().substring(1).trim() === roomName);
    });

    // Close sidebar on mobile
    $('sidebar').classList.remove('open');
}

function showCreateRoom() {
    const input = $('create-room-input');
    input.classList.toggle('hidden');
    if (!input.classList.contains('hidden')) $('new-room-name').focus();
}

function createRoom() {
    const name = $('new-room-name').value.trim();
    if (!name) return;
    ws.send(JSON.stringify({ type: 'create_room', room_name: name }));
    $('new-room-name').value = '';
    $('create-room-input').classList.add('hidden');
}

// ─── Online Users ────────────────────────────────────────
function updateOnlineUsers(users) {
    onlineCount.textContent = users.length;
    userList.innerHTML = '';
    users.forEach(u => {
        const li = document.createElement('li');
        const color = getAvatarColor(u);
        const initial = u.charAt(0).toUpperCase();
        li.innerHTML = `
            <div class="user-list-avatar" style="background:${color}">${initial}</div>
            <span>${escapeHtml(u)}</span>
            <span class="online-dot"></span>
        `;
        userList.appendChild(li);
    });
}

// ─── Sending Messages ────────────────────────────────────
function sendMessage(e) {
    e.preventDefault();
    const content = msgInput.value.trim();
    if (!content || !ws || ws.readyState !== WebSocket.OPEN) return;

    ws.send(JSON.stringify({ type: 'message', content, room: currentRoom }));
    msgInput.value = '';
    msgInput.focus();
}

// ─── Typing Indicator ───────────────────────────────────
let typingTimer = null;
msgInput && msgInput.addEventListener('input', () => {
    if (ws && ws.readyState === WebSocket.OPEN && currentUser) {
        ws.send(JSON.stringify({ type: 'typing', room: currentRoom }));
    }
});

function showTypingIndicator(username) {
    typingIndicator.classList.remove('hidden');
    typingText.textContent = username + ' is typing...';
    clearTimeout(typingTimer);
    typingTimer = setTimeout(() => typingIndicator.classList.add('hidden'), 2000);
}

// ─── Sidebar Toggle (Mobile) ────────────────────────────
function toggleSidebar() {
    $('sidebar').classList.toggle('open');
}

// ─── Utilities ───────────────────────────────────────────
function scrollToBottom() {
    const container = $('messages-container');
    requestAnimationFrame(() => { container.scrollTop = container.scrollHeight; });
}

function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}

function getAvatarColor(name) {
    let hash = 0;
    for (let i = 0; i < name.length; i++) hash = name.charCodeAt(i) + ((hash << 5) - hash);
    return avatarColors[Math.abs(hash) % avatarColors.length];
}

function formatTime(ts) {
    if (ts.length <= 5) return ts; // Already "HH:mm"
    try {
        const d = new Date(ts);
        if (!isNaN(d)) return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    } catch(e) {}
    return ts.substring(11, 16) || ts;
}

// Enter key in create room input
document.addEventListener('DOMContentLoaded', () => {
    const roomInput = $('new-room-name');
    if (roomInput) {
        roomInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') { e.preventDefault(); createRoom(); }
        });
    }
});

// ─── Initialize ──────────────────────────────────────────
connectWebSocket();
