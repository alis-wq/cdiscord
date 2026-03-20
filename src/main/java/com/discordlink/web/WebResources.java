package com.discordlink.web;

public class WebResources {

    public static final String INDEX_HTML = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>CDiscord Setup</title>
                <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet">
                <style>
                    :root {
                        --bg-dark: #0f172a;
                        --bg-card: #1e293b;
                        --bg-input: #334155;
                        --primary: #6366f1;
                        --primary-hover: #818cf8;
                        --success: #22c55e;
                        --error: #ef4444;
                        --text: #f8fafc;
                        --text-muted: #94a3b8;
                        --border: #475569;
                        --glow: rgba(99, 102, 241, 0.3);
                    }

                    * {
                        margin: 0;
                        padding: 0;
                        box-sizing: border-box;
                        font-family: 'Inter', system-ui, sans-serif;
                    }

                    body {
                        background: var(--bg-dark);
                        background-image: radial-gradient(ellipse at top, rgba(99, 102, 241, 0.1) 0%, transparent 50%);
                        color: var(--text);
                        min-height: 100vh;
                        display: flex;
                        justify-content: center;
                        align-items: center;
                        padding: 1rem;
                    }

                    .container {
                        width: 100%;
                        max-width: 520px;
                    }

                    .card {
                        background: var(--bg-card);
                        border: 1px solid var(--border);
                        border-radius: 16px;
                        padding: 2rem;
                        box-shadow: 0 25px 50px rgba(0, 0, 0, 0.5), 0 0 60px var(--glow);
                        transition: transform 0.3s ease;
                    }

                    .logo {
                        text-align: center;
                        margin-bottom: 1.5rem;
                    }

                    .logo-icon {
                        width: 64px;
                        height: 64px;
                        background: linear-gradient(135deg, var(--primary), #a855f7);
                        border-radius: 16px;
                        display: inline-flex;
                        align-items: center;
                        justify-content: center;
                        font-size: 2rem;
                        margin-bottom: 0.75rem;
                        box-shadow: 0 8px 24px rgba(99, 102, 241, 0.3);
                    }

                    h1 {
                        font-size: 1.5rem;
                        font-weight: 700;
                        margin-bottom: 0.25rem;
                        background: linear-gradient(90deg, #fff, #94a3b8);
                        -webkit-background-clip: text;
                        -webkit-text-fill-color: transparent;
                    }

                    .subtitle {
                        color: var(--text-muted);
                        font-size: 0.875rem;
                    }

                    .form-group {
                        margin-bottom: 1.25rem;
                    }

                    label {
                        display: block;
                        font-size: 0.875rem;
                        font-weight: 500;
                        color: var(--text-muted);
                        margin-bottom: 0.5rem;
                    }

                    input, select {
                        width: 100%;
                        padding: 0.75rem 1rem;
                        background: var(--bg-input);
                        border: 1px solid var(--border);
                        border-radius: 8px;
                        color: var(--text);
                        font-size: 0.95rem;
                        transition: all 0.2s;
                    }

                    input:focus, select:focus {
                        outline: none;
                        border-color: var(--primary);
                        box-shadow: 0 0 0 3px var(--glow);
                    }

                    input::placeholder {
                        color: var(--text-muted);
                        opacity: 0.6;
                    }

                    button {
                        width: 100%;
                        padding: 0.875rem 1.5rem;
                        background: linear-gradient(135deg, var(--primary), #7c3aed);
                        color: white;
                        border: none;
                        border-radius: 8px;
                        font-size: 1rem;
                        font-weight: 600;
                        cursor: pointer;
                        transition: all 0.3s;
                        position: relative;
                        overflow: hidden;
                    }

                    button:hover {
                        transform: translateY(-2px);
                        box-shadow: 0 8px 24px rgba(99, 102, 241, 0.4);
                    }

                    button:disabled {
                        opacity: 0.6;
                        cursor: not-allowed;
                        transform: none;
                    }

                    button.secondary {
                        background: var(--bg-input);
                        border: 1px solid var(--border);
                    }

                    button.secondary:hover {
                        background: var(--border);
                    }

                    .hidden {
                        display: none !important;
                    }

                    .status-message {
                        padding: 0.75rem;
                        border-radius: 8px;
                        font-size: 0.875rem;
                        margin-top: 1rem;
                        display: none;
                    }

                    .status-message.show {
                        display: block;
                    }

                    .status-message.error {
                        background: rgba(239, 68, 68, 0.15);
                        border: 1px solid var(--error);
                        color: #fca5a5;
                    }

                    .status-message.success {
                        background: rgba(34, 197, 94, 0.15);
                        border: 1px solid var(--success);
                        color: #86efac;
                    }

                    .step-indicator {
                        display: flex;
                        justify-content: center;
                        gap: 0.5rem;
                        margin-bottom: 1.5rem;
                    }

                    .step-dot {
                        width: 10px;
                        height: 10px;
                        border-radius: 50%;
                        background: var(--border);
                        transition: all 0.3s;
                    }

                    .step-dot.active {
                        background: var(--primary);
                        box-shadow: 0 0 12px var(--primary);
                    }

                    .step-dot.completed {
                        background: var(--success);
                    }

                    .divider {
                        height: 1px;
                        background: linear-gradient(90deg, transparent, var(--border), transparent);
                        margin: 1.5rem 0;
                    }

                    .info-box {
                        background: rgba(99, 102, 241, 0.1);
                        border: 1px solid rgba(99, 102, 241, 0.3);
                        border-radius: 8px;
                        padding: 1rem;
                        margin-bottom: 1.5rem;
                    }

                    .info-box p {
                        font-size: 0.875rem;
                        color: var(--text-muted);
                        line-height: 1.5;
                    }

                    .success-icon {
                        width: 80px;
                        height: 80px;
                        background: linear-gradient(135deg, var(--success), #15803d);
                        border-radius: 50%;
                        display: flex;
                        align-items: center;
                        justify-content: center;
                        font-size: 2.5rem;
                        margin: 0 auto 1.5rem;
                        animation: pulse 2s infinite;
                    }

                    @keyframes pulse {
                        0%, 100% { box-shadow: 0 0 0 0 rgba(34, 197, 94, 0.4); }
                        50% { box-shadow: 0 0 0 20px rgba(34, 197, 94, 0); }
                    }

                    .footer {
                        text-align: center;
                        margin-top: 1.5rem;
                        color: var(--text-muted);
                        font-size: 0.75rem;
                    }
                </style>
            </head>
            <body>
                <div class="container">
                    <!-- Step 1: Authentication -->
                    <div id="auth-step" class="card">
                        <div class="step-indicator">
                            <div class="step-dot active"></div>
                            <div class="step-dot"></div>
                            <div class="step-dot"></div>
                            <div class="step-dot"></div>
                            <div class="step-dot"></div>
                            <div class="step-dot"></div>
                        </div>
                        <div class="logo">
                            <div class="logo-icon">🔗</div>
                            <h1>CDiscord Setup</h1>
                            <p class="subtitle">Multi-server Discord integration</p>
                        </div>
                        <div class="info-box">
                            <p>Enter the security token from your server console to begin setup.</p>
                        </div>
                        <div class="form-group">
                            <label for="auth-token">Security Token</label>
                            <input type="password" id="auth-token" placeholder="Enter token from console...">
                        </div>
                        <button id="btn-auth" onclick="authenticate()">Continue Setup</button>
                        <div id="auth-msg" class="status-message"></div>
                        <div class="footer">Powered by CDiscord</div>
                    </div>

                    <!-- Step 2: Bot Connection -->
                    <div id="bot-step" class="card hidden">
                        <div class="step-indicator">
                            <div class="step-dot completed"></div>
                            <div class="step-dot active"></div>
                            <div class="step-dot"></div>
                            <div class="step-dot"></div>
                            <div class="step-dot"></div>
                            <div class="step-dot"></div>
                        </div>
                        <div class="logo">
                            <div class="logo-icon">🤖</div>
                            <h1>Connect Discord Bot</h1>
                            <p class="subtitle">Link your Discord bot to the server</p>
                        </div>
                        <div class="form-group">
                            <label for="bot-token">Bot Token</label>
                            <input type="password" id="bot-token" placeholder="Paste from Discord Developer Portal...">
                        </div>
                        <button onclick="connectBot()">Connect Bot</button>
                        <div id="bot-msg" class="status-message"></div>
                    </div>

                    <!-- Step 3: Configuration -->
                    <div id="config-step" class="card hidden">
                        <div class="step-indicator">
                            <div class="step-dot completed"></div>
                            <div class="step-dot completed"></div>
                            <div class="step-dot active"></div>
                            <div class="step-dot"></div>
                            <div class="step-dot"></div>
                            <div class="step-dot"></div>
                        </div>
                        <div class="logo">
                            <div class="logo-icon">⚙️</div>
                            <h1>Configure Plugin</h1>
                            <p class="subtitle">Set up channels and roles</p>
                        </div>

                        <div class="form-group">
                            <label for="guild-select">Discord Server</label>
                            <select id="guild-select" onchange="loadChannels()">
                                <option value="">Select a server...</option>
                            </select>
                        </div>

                        <div id="guild-config" class="hidden">
                            <div class="divider"></div>

                            <div class="form-group">
                                <label for="category-select">Report Category</label>
                                <select id="category-select">
                                    <option value="">Select category for tickets...</option>
                                </select>
                            </div>

                            <div class="form-group">
                                <label for="archive-category-select">Archive Category</label>
                                <select id="archive-category-select">
                                    <option value="">Select category for closed tickets...</option>
                                </select>
                            </div>

                            <div class="form-group">
                                <label for="role-select">Staff Role</label>
                                <select id="role-select">
                                    <option value="">Select role for staff access...</option>
                                </select>
                            </div>

                            <div class="form-group">
                                <label for="log-channel-select">Log Channel (Optional)</label>
                                <select id="log-channel-select">
                                    <option value="">Disable logging</option>
                                </select>
                            </div>

                            <div class="divider"></div>

                            <div class="form-group">
                                <label for="activity-input">Bot Status Message</label>
                                <input type="text" id="activity-input" placeholder="e.g., Watching your server">
                            </div>

                            <div class="form-group">
                                <label for="lang-select">Language</label>
                                <select id="lang-select">
                                    <option value="en">English</option>
                                    <option value="tr">Türkçe</option>
                                </select>
                            </div>

                            <button onclick="saveConfig()">Save & Continue</button>
                        </div>

                        <div id="config-msg" class="status-message"></div>
                    </div>

                    <!-- Step 4: OAuth2 Settings -->
                    <div id="oauth-step" class="card hidden">
                        <div class="step-indicator">
                            <div class="step-dot completed"></div>
                            <div class="step-dot completed"></div>
                            <div class="step-dot completed"></div>
                            <div class="step-dot active"></div>
                            <div class="step-dot"></div>
                            <div class="step-dot"></div>
                        </div>
                        <div class="logo">
                            <div class="logo-icon">🔐</div>
                            <h1>OAuth2 Settings</h1>
                            <p class="subtitle">Discord account linking (optional)</p>
                        </div>
                        <div class="info-box">
                            <p>Configure OAuth2 for Discord account linking. Get these from the <a href="https://discord.com/developers/applications" target="_blank" style="color: var(--primary);">Discord Developer Portal</a> → OAuth2 section.</p>
                        </div>
                        <div class="form-group">
                            <label for="oauth-client-id">Client ID</label>
                            <input type="text" id="oauth-client-id" placeholder="e.g., 123456789012345678">
                        </div>
                        <div class="form-group">
                            <label for="oauth-client-secret">Client Secret</label>
                            <input type="password" id="oauth-client-secret" placeholder="Your OAuth2 client secret">
                        </div>
                        <div class="form-group">
                            <label for="oauth-redirect-uri">Redirect URI</label>
                            <input type="text" id="oauth-redirect-uri" placeholder="e.g., http://yourserver:8080/callback">
                        </div>
                        <div class="form-group">
                            <label for="oauth-scope">Scope</label>
                            <input type="text" id="oauth-scope" value="identify guilds" placeholder="identify guilds">
                        </div>
                        <div style="display: flex; gap: 0.5rem;">
                            <button class="secondary" onclick="skipStep('oauth-step','transcript-step')">Skip</button>
                            <button onclick="saveOAuth()">Save & Continue</button>
                        </div>
                        <div id="oauth-msg" class="status-message"></div>
                    </div>

                    <!-- Step 5: Transcript Settings -->
                    <div id="transcript-step" class="card hidden">
                        <div class="step-indicator">
                            <div class="step-dot completed"></div>
                            <div class="step-dot completed"></div>
                            <div class="step-dot completed"></div>
                            <div class="step-dot completed"></div>
                            <div class="step-dot active"></div>
                            <div class="step-dot"></div>
                        </div>
                        <div class="logo">
                            <div class="logo-icon">📝</div>
                            <h1>Transcript Settings</h1>
                            <p class="subtitle">Ticket transcript web viewer (optional)</p>
                        </div>
                        <div class="info-box">
                            <p>Configure the transcript viewer for ticket history. This runs a separate web server to display ticket transcripts.</p>
                        </div>
                        <div class="form-group">
                            <label for="transcript-enabled">Enabled</label>
                            <select id="transcript-enabled">
                                <option value="true">Enabled</option>
                                <option value="false">Disabled</option>
                            </select>
                        </div>
                        <div class="form-group">
                            <label for="transcript-port">Port</label>
                            <input type="number" id="transcript-port" value="8082" placeholder="8082">
                        </div>
                        <div class="form-group">
                            <label for="transcript-base-url">Base URL</label>
                            <input type="text" id="transcript-base-url" placeholder="e.g., http://yourserver:8082">
                        </div>
                        <div class="form-group">
                            <label for="transcript-expiry">Token Expiry (hours)</label>
                            <input type="number" id="transcript-expiry" value="48" placeholder="48">
                        </div>
                        <div style="display: flex; gap: 0.5rem;">
                            <button class="secondary" onclick="skipStep('transcript-step','db-step')">Skip</button>
                            <button onclick="saveTranscript()">Save & Continue</button>
                        </div>
                        <div id="transcript-msg" class="status-message"></div>
                    </div>

                    <!-- Step 6: Database Settings -->
                    <div id="db-step" class="card hidden">
                        <div class="step-indicator">
                            <div class="step-dot completed"></div>
                            <div class="step-dot completed"></div>
                            <div class="step-dot completed"></div>
                            <div class="step-dot completed"></div>
                            <div class="step-dot completed"></div>
                            <div class="step-dot active"></div>
                        </div>
                        <div class="logo">
                            <div class="logo-icon">🗄️</div>
                            <h1>Database Settings</h1>
                            <p class="subtitle">MySQL for multi-server sync (optional)</p>
                        </div>
                        <div class="info-box">
                            <p>Enable MySQL database for multi-server synchronization. All connected servers will share the same configuration and link data.</p>
                        </div>
                        <div class="form-group">
                            <label for="db-enabled">Enabled</label>
                            <select id="db-enabled">
                                <option value="false">Disabled</option>
                                <option value="true">Enabled</option>
                            </select>
                        </div>
                        <div class="form-group">
                            <label for="db-host">Host</label>
                            <input type="text" id="db-host" value="localhost" placeholder="localhost">
                        </div>
                        <div class="form-group">
                            <label for="db-port">Port</label>
                            <input type="number" id="db-port" value="3306" placeholder="3306">
                        </div>
                        <div class="form-group">
                            <label for="db-name">Database Name</label>
                            <input type="text" id="db-name" value="cdiscord" placeholder="cdiscord">
                        </div>
                        <div class="form-group">
                            <label for="db-user">Username</label>
                            <input type="text" id="db-user" value="root" placeholder="root">
                        </div>
                        <div class="form-group">
                            <label for="db-password">Password</label>
                            <input type="password" id="db-password" placeholder="Database password">
                        </div>
                        <div class="form-group">
                            <label for="db-prefix">Table Prefix</label>
                            <input type="text" id="db-prefix" value="dl_" placeholder="dl_">
                        </div>
                        <div style="display: flex; gap: 0.5rem;">
                            <button class="secondary" onclick="skipStep('db-step','success-step')">Skip</button>
                            <button onclick="saveDatabase()">Save & Finish</button>
                        </div>
                        <div id="db-msg" class="status-message"></div>
                    </div>

                    <!-- Success Step -->
                    <div id="success-step" class="card hidden">
                        <div class="success-icon">✓</div>
                        <h1 style="text-align: center; background: none; -webkit-text-fill-color: var(--text);">Setup Complete!</h1>
                        <p style="text-align: center; color: var(--text-muted); margin: 1rem 0;">
                            Your Discord bot is now connected and ready to use.
                            All servers sharing this database will sync automatically.
                        </p>
                        <div class="info-box">
                            <p>You can close this page and return to your Minecraft server.</p>
                        </div>
                    </div>
                </div>

                <script>
                    let authToken = '';

                    async function authenticate() {
                        const token = document.getElementById('auth-token').value;
                        const btn = document.getElementById('btn-auth');
                        const msg = document.getElementById('auth-msg');

                        if (!token) {
                            showMessage(msg, 'Please enter the security token.', 'error');
                            return;
                        }

                        btn.disabled = true;
                        btn.textContent = 'Verifying...';

                        try {
                            const res = await fetch('/api/auth', {
                                method: 'POST',
                                headers: { 'Content-Type': 'text/plain' },
                                body: token.trim()
                            });

                            if (res.ok) {
                                authToken = token;
                                document.getElementById('auth-step').classList.add('hidden');
                                document.getElementById('bot-step').classList.remove('hidden');
                            } else {
                                showMessage(msg, 'Invalid token. Check server console.', 'error');
                            }
                        } catch (e) {
                            showMessage(msg, 'Connection error. Is the server running?', 'error');
                        } finally {
                            btn.disabled = false;
                            btn.textContent = 'Continue Setup';
                        }
                    }

                    async function connectBot() {
                        const botToken = document.getElementById('bot-token').value;
                        const msg = document.getElementById('bot-msg');

                        if (!botToken) {
                            showMessage(msg, 'Please enter the bot token.', 'error');
                            return;
                        }

                        try {
                            showMessage(msg, 'Connecting to Discord...', 'success');

                            const res = await fetch('/api/connect-bot', {
                                method: 'POST',
                                headers: { 'Authorization': authToken },
                                body: botToken
                            });

                            if (res.ok) {
                                const guilds = await res.json();
                                const select = document.getElementById('guild-select');
                                select.innerHTML = '<option value="">Select a server...</option>';
                                guilds.forEach(g => {
                                    select.add(new Option(g.name, g.id));
                                });

                                document.getElementById('bot-step').classList.add('hidden');
                                document.getElementById('config-step').classList.remove('hidden');
                            } else {
                                showMessage(msg, 'Invalid bot token or connection failed.', 'error');
                            }
                        } catch (e) {
                            showMessage(msg, 'Network error.', 'error');
                        }
                    }

                    async function loadChannels() {
                        const guildId = document.getElementById('guild-select').value;
                        if (!guildId) {
                            document.getElementById('guild-config').classList.add('hidden');
                            return;
                        }

                        try {
                            const res = await fetch('/api/guild-data/' + guildId, {
                                headers: { 'Authorization': authToken }
                            });
                            const data = await res.json();

                            const catSelect = document.getElementById('category-select');
                            const archiveSelect = document.getElementById('archive-category-select');
                            const roleSelect = document.getElementById('role-select');
                            const logSelect = document.getElementById('log-channel-select');

                            catSelect.innerHTML = '<option value="">Select category for tickets...</option>';
                            archiveSelect.innerHTML = '<option value="">Select category for closed tickets...</option>';
                            roleSelect.innerHTML = '<option value="">Select role for staff access...</option>';
                            logSelect.innerHTML = '<option value="">Disable logging</option>';

                            data.categories.forEach(c => {
                                catSelect.add(new Option(c.name, c.id));
                                archiveSelect.add(new Option(c.name, c.id));
                            });

                            data.roles.filter(r => r.name !== '@everyone').forEach(r => {
                                roleSelect.add(new Option(r.name, r.id));
                            });

                            data.channels.forEach(c => {
                                logSelect.add(new Option('#' + c.name, c.id));
                            });

                            document.getElementById('guild-config').classList.remove('hidden');
                        } catch (e) {
                            console.error(e);
                        }
                    }

                    async function saveConfig() {
                        const msg = document.getElementById('config-msg');
                        const logChannel = document.getElementById('log-channel-select').value;

                        const config = {
                            botToken: document.getElementById('bot-token').value,
                            guildId: document.getElementById('guild-select').value,
                            categoryId: document.getElementById('category-select').value,
                            archiveCategoryId: document.getElementById('archive-category-select').value,
                            staffRoleId: document.getElementById('role-select').value,
                            language: document.getElementById('lang-select').value,
                            logsEnabled: logChannel ? "true" : "false",
                            logChannelId: logChannel,
                            botActivity: document.getElementById('activity-input').value
                        };

                        try {
                            showMessage(msg, 'Saving configuration...', 'success');

                            const res = await fetch('/api/save', {
                                method: 'POST',
                                headers: {
                                    'Authorization': authToken,
                                    'Content-Type': 'application/json'
                                },
                                body: JSON.stringify(config)
                            });

                            if (res.ok) {
                                document.getElementById('config-step').classList.add('hidden');
                                document.getElementById('oauth-step').classList.remove('hidden');
                            } else {
                                showMessage(msg, 'Failed to save configuration.', 'error');
                            }
                        } catch (e) {
                            showMessage(msg, 'Network error.', 'error');
                        }
                    }

                    function skipStep(from, to) {
                        document.getElementById(from).classList.add('hidden');
                        document.getElementById(to).classList.remove('hidden');
                    }

                    async function saveAdvanced(data, fromStep, toStep, msgId) {
                        const msg = document.getElementById(msgId);
                        try {
                            showMessage(msg, 'Saving...', 'success');
                            const res = await fetch('/api/save-advanced', {
                                method: 'POST',
                                headers: {
                                    'Authorization': authToken,
                                    'Content-Type': 'application/json'
                                },
                                body: JSON.stringify(data)
                            });
                            if (res.ok) {
                                document.getElementById(fromStep).classList.add('hidden');
                                document.getElementById(toStep).classList.remove('hidden');
                            } else {
                                showMessage(msg, 'Failed to save.', 'error');
                            }
                        } catch (e) {
                            showMessage(msg, 'Network error.', 'error');
                        }
                    }

                    function saveOAuth() {
                        saveAdvanced({
                            section: 'oauth2',
                            client_id: document.getElementById('oauth-client-id').value,
                            client_secret: document.getElementById('oauth-client-secret').value,
                            redirect_uri: document.getElementById('oauth-redirect-uri').value,
                            scope: document.getElementById('oauth-scope').value
                        }, 'oauth-step', 'transcript-step', 'oauth-msg');
                    }

                    function saveTranscript() {
                        saveAdvanced({
                            section: 'transcript',
                            enabled: document.getElementById('transcript-enabled').value,
                            port: document.getElementById('transcript-port').value,
                            base_url: document.getElementById('transcript-base-url').value,
                            token_expiry_hours: document.getElementById('transcript-expiry').value
                        }, 'transcript-step', 'db-step', 'transcript-msg');
                    }

                    function saveDatabase() {
                        saveAdvanced({
                            section: 'database',
                            enabled: document.getElementById('db-enabled').value,
                            host: document.getElementById('db-host').value,
                            port: document.getElementById('db-port').value,
                            database: document.getElementById('db-name').value,
                            user: document.getElementById('db-user').value,
                            password: document.getElementById('db-password').value,
                            table_prefix: document.getElementById('db-prefix').value
                        }, 'db-step', 'success-step', 'db-msg');
                    }

                    function showMessage(el, text, type) {
                        el.textContent = text;
                        el.className = 'status-message show ' + type;
                    }
                </script>
            </body>
            </html>
            """;

    public static final String CSS = """
                :root {
                    --bg-dark: #0f172a;
                    --bg-card: #1e293b;
                    --primary: #6366f1;
                    --text: #f8fafc;
                    --text-muted: #94a3b8;
                }

                * {
                    margin: 0;
                    padding: 0;
                    box-sizing: border-box;
                    font-family: 'Inter', system-ui, sans-serif;
                }

                body {
                    background: var(--bg-dark);
                    color: var(--text);
                    min-height: 100vh;
                    display: flex;
                    justify-content: center;
                    align-items: center;
                }

                .container {
                    width: 100%;
                    max-width: 480px;
                    padding: 2rem;
                }

                .card {
                    background: var(--bg-card);
                    border-radius: 16px;
                    padding: 2rem;
                    text-align: center;
                }

                h1 {
                    font-size: 1.5rem;
                    margin-bottom: 0.5rem;
                }

                p {
                    color: var(--text-muted);
                    margin-bottom: 1.5rem;
                }

                .avatar {
                    width: 80px;
                    height: 80px;
                    border-radius: 50%;
                    border: 3px solid var(--primary);
                }

                .avatar-container {
                    display: flex;
                    justify-content: center;
                    align-items: center;
                    gap: 1rem;
                    margin-bottom: 1.5rem;
                }

                .link-icon {
                    font-size: 1.5rem;
                    color: var(--primary);
                }
            """;

    public static String getErrorPage(String message) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Error</title>
                    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet">
                    <style>
                        :root {
                            --bg-dark: #0f172a;
                            --bg-card: #1e293b;
                            --error: #ef4444;
                            --text: #f8fafc;
                            --text-muted: #94a3b8;
                        }
                        * { margin: 0; padding: 0; box-sizing: border-box; font-family: 'Inter', sans-serif; }
                        body {
                            background: var(--bg-dark);
                            color: var(--text);
                            min-height: 100vh;
                            display: flex;
                            justify-content: center;
                            align-items: center;
                            padding: 1rem;
                        }
                        .card {
                            background: var(--bg-card);
                            border: 1px solid var(--error);
                            border-radius: 16px;
                            padding: 2rem;
                            text-align: center;
                            max-width: 400px;
                        }
                        .error-icon {
                            width: 64px;
                            height: 64px;
                            background: rgba(239, 68, 68, 0.2);
                            border-radius: 50%;
                            display: inline-flex;
                            align-items: center;
                            justify-content: center;
                            font-size: 2rem;
                            margin-bottom: 1rem;
                        }
                        h1 { color: var(--error); margin-bottom: 0.5rem; }
                        p { color: var(--text-muted); }
                    </style>
                </head>
                <body>
                    <div class="card">
                        <div class="error-icon">❌</div>
                        <h1>Link Failed</h1>
                        <p>%s</p>
                    </div>
                </body>
                </html>
                """
                .formatted(message);
    }

    public static String getSuccessPage(String username, String avatarUrl, String mcName) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Linked!</title>
                    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet">
                    <style>
                        :root {
                            --bg-dark: #0f172a;
                            --bg-card: #1e293b;
                            --primary: #6366f1;
                            --success: #22c55e;
                            --text: #f8fafc;
                            --text-muted: #94a3b8;
                        }
                        * { margin: 0; padding: 0; box-sizing: border-box; font-family: 'Inter', sans-serif; }
                        body {
                            background: var(--bg-dark);
                            background-image: radial-gradient(ellipse at top, rgba(34, 197, 94, 0.1) 0%%, transparent 50%%);
                            color: var(--text);
                            min-height: 100vh;
                            display: flex;
                            justify-content: center;
                            align-items: center;
                            padding: 1rem;
                        }
                        .card {
                            background: var(--bg-card);
                            border: 1px solid var(--success);
                            border-radius: 16px;
                            padding: 2rem;
                            text-align: center;
                            max-width: 420px;
                            box-shadow: 0 0 60px rgba(34, 197, 94, 0.2);
                        }
                        .avatar-container {
                            display: flex;
                            justify-content: center;
                            align-items: center;
                            gap: 1rem;
                            margin-bottom: 1.5rem;
                        }
                        .avatar {
                            width: 80px;
                            height: 80px;
                            border-radius: 50%%;
                            border: 3px solid var(--primary);
                        }
                        .link-icon {
                            font-size: 2rem;
                            color: var(--success);
                            animation: pulse 1.5s infinite;
                        }
                        @keyframes pulse {
                            0%%, 100%% { transform: scale(1); }
                            50%% { transform: scale(1.2); }
                        }
                        h1 { color: var(--success); margin-bottom: 0.5rem; }
                        p { color: var(--text-muted); line-height: 1.6; }
                        strong { color: var(--text); }
                    </style>
                </head>
                <body>
                    <div class="card">
                        <div class="avatar-container">
                            <img src="https://mc-heads.net/avatar/%s/100" class="avatar" alt="MC">
                            <div class="link-icon">🔗</div>
                            <img src="%s" class="avatar" onerror="this.src='https://cdn.discordapp.com/embed/avatars/0.png'" alt="DC">
                        </div>
                        <h1>Successfully Linked!</h1>
                        <p>Your Discord account <strong>%s</strong> is now connected.</p>
                        <p style="margin-top: 1rem;">You can close this page and return to the game.</p>
                    </div>
                </body>
                </html>
                """
                .formatted(mcName, avatarUrl, username);
    }
}
