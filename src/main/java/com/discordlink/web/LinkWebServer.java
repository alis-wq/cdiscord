package com.discordlink.web;

import com.discordlink.core.DiscordLinkPlugin;
import com.discordlink.managers.ConfigManager;
import fi.iki.elonen.NanoHTTPD;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.logging.Level;
import java.util.Map;

public class LinkWebServer extends NanoHTTPD {

    private final DiscordLinkPlugin plugin;
    private final HttpClient httpClient;

    public LinkWebServer(DiscordLinkPlugin plugin, int port) {
        super(port);
        this.plugin = plugin;
        this.httpClient = HttpClient.newHttpClient();
    }

    @Override
    public Response serve(IHTTPSession session) {
        String uri = session.getUri();
        Method method = session.getMethod();

        if (uri.equals("/verify")) {
            return handleVerify(session);
        } else if (uri.equals("/callback")) {
            return handleCallback(session);
        } else if (uri.equals("/style.css")) {
            return newFixedLengthResponse(Response.Status.OK, "text/css", WebResources.CSS);
        }

        return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not Found");
    }

    private Response handleVerify(IHTTPSession session) {
        Map<String, String> parms = session.getParms();
        String token = parms.get("token");

        if (token == null || token.isEmpty()) {
            return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/html",
                    WebResources.getErrorPage("Missing Token"));
        }

        UUID uuid = plugin.getLinkManager().getUuidFromToken(token);
        if (uuid == null) {
            return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/html",
                    WebResources.getErrorPage("Invalid or Expired Token"));
        }

        ConfigManager config = plugin.getConfigManager();
        String clientId = config.getClientId();
        String redirectUri = config.getRedirectUri();
        String scope = config.getScope();

        if (clientId == null || redirectUri == null) {
            return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/html",
                    WebResources.getErrorPage("Server Misconfiguration"));
        }

        String discordAuthUrl = String.format(
                "https://discord.com/api/oauth2/authorize?client_id=%s&redirect_uri=%s&response_type=code&scope=%s&state=%s",
                clientId,
                java.net.URLEncoder.encode(redirectUri, StandardCharsets.UTF_8),
                scope,
                token);

        Response response = newFixedLengthResponse(Response.Status.REDIRECT, "text/html", "");
        response.addHeader("Location", discordAuthUrl);
        return response;
    }

    private Response handleCallback(IHTTPSession session) {
        Map<String, String> parms = session.getParms();
        String code = parms.get("code");
        String state = parms.get("state"); // This is our token

        if (code == null || state == null) {
            return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/html",
                    WebResources.getErrorPage("Invalid Callback"));
        }

        UUID uuid = plugin.getLinkManager().getUuidFromToken(state);
        if (uuid == null) {
            return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/html",
                    WebResources.getErrorPage("Session Expired - generate a new link in-game"));
        }

        try {
            // Exchange Code for Access Token
            JsonObject tokenResponse = exchangeCode(code);
            if (tokenResponse == null || !tokenResponse.has("access_token")) {
                return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/html",
                        WebResources.getErrorPage("Failed to exchange code"));
            }

            String accessToken = tokenResponse.get("access_token").getAsString();

            // Get User Info
            JsonObject userResponse = getUserInfo(accessToken);
            if (userResponse == null || !userResponse.has("id")) {
                return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/html",
                        WebResources.getErrorPage("Failed to fetch user info"));
            }

            String discordId = userResponse.get("id").getAsString();
            String username = userResponse.get("username").getAsString();
            String avatar = userResponse.has("avatar") && !userResponse.get("avatar").isJsonNull()
                    ? userResponse.get("avatar").getAsString()
                    : null;
            String discriminator = userResponse.has("discriminator") ? userResponse.get("discriminator").getAsString()
                    : "0";

            // Check if Discord ID is already linked
            if (plugin.getLinkManager().isDiscordLinked(discordId)) {
                return newFixedLengthResponse(Response.Status.CONFLICT, "text/html",
                        WebResources.getErrorPage("This Discord account is already linked!"));
            }

            // Link!
            plugin.getLinkManager().linkAccount(uuid, discordId);
            plugin.getLinkManager().removeWebToken(state);

            // Notify In-Game
            // Verify Code locally
            org.bukkit.OfflinePlayer offlinePlayer = plugin.getServer().getOfflinePlayer(uuid);
            String mcName = (offlinePlayer.getName() != null) ? offlinePlayer.getName() : "Steve";

            org.bukkit.entity.Player player = offlinePlayer.getPlayer();
            if (player != null && player.isOnline()) {
                String msg = plugin.getMessageManager().getMessage("link.success_linked");
                player.sendMessage(msg);
                player.sendMessage("§aLinked to: " + username + (discriminator.equals("0") ? "" : "#" + discriminator));
            }

            // Construct Avatar URL
            String avatarUrl = (avatar != null)
                    ? "https://cdn.discordapp.com/avatars/" + discordId + "/" + avatar + ".png"
                    : "https://cdn.discordapp.com/embed/avatars/0.png";

            return newFixedLengthResponse(Response.Status.OK, "text/html",
                    WebResources.getSuccessPage(username, avatarUrl, mcName));

        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "OAuth Error", e);
            return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/html",
                    WebResources.getErrorPage("Internal Error: " + e.getMessage()));
        }
    }

    private JsonObject exchangeCode(String code) throws Exception {
        ConfigManager config = plugin.getConfigManager();
        String clientId = config.getClientId();
        String clientSecret = config.getClientSecret();
        String redirectUri = config.getRedirectUri();

        String body = String.format(
                "client_id=%s&client_secret=%s&grant_type=authorization_code&code=%s&redirect_uri=%s",
                clientId, clientSecret, code, redirectUri);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://discord.com/api/oauth2/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    private JsonObject getUserInfo(String accessToken) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://discord.com/api/users/@me"))
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }
}
