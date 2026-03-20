package com.discordlink.web;

import com.discordlink.core.DiscordLinkPlugin;
import com.discordlink.managers.Report;
import com.discordlink.managers.TranscriptManager;
import fi.iki.elonen.NanoHTTPD;

import java.io.IOException;

/**
 * Transcript görüntüleme web sunucusu
 * Port 8082'de çalışır (setup sunucusu 8081'de)
 */
public class TranscriptWebServer extends NanoHTTPD {
    private final DiscordLinkPlugin plugin;
    private final TranscriptManager transcriptManager;

    public TranscriptWebServer(DiscordLinkPlugin plugin, int port) throws IOException {
        super(port);
        this.plugin = plugin;
        this.transcriptManager = plugin.getTranscriptManager();
        start(NanoHTTPD.SOCKET_READ_TIMEOUT, false);
        plugin.getLogger().info("Transcript web sunucusu port " + port + "'de başlatıldı!");
    }

    @Override
    public Response serve(IHTTPSession session) {
        String uri = session.getUri();

        // CORS headers
        Response response;

        if (uri.startsWith("/transcript/")) {
            response = handleTranscript(uri);
        } else if (uri.equals("/") || uri.equals("/health")) {
            response = newFixedLengthResponse(Response.Status.OK, "text/plain", "Transcript Server Active");
        } else {
            response = newFixedLengthResponse(Response.Status.NOT_FOUND, "text/html", getNotFoundHtml());
        }

        response.addHeader("Access-Control-Allow-Origin", "*");
        return response;
    }

    private Response handleTranscript(String uri) {
        // /transcript/{token} formatını ayrıştır
        String token = uri.substring("/transcript/".length());

        if (token.isEmpty()) {
            return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/html",
                    getErrorHtml("Geçersiz İstek", "Token belirtilmedi."));
        }

        // Token'ı doğrula
        Integer reportId = transcriptManager.validateToken(token);
        if (reportId == null) {
            return newFixedLengthResponse(Response.Status.FORBIDDEN, "text/html",
                    getErrorHtml("Erişim Reddedildi", "Bu transcript bağlantısı geçersiz veya süresi dolmuş."));
        }

        // Raporu al
        Report report = plugin.getReportManager().getReport(reportId);
        if (report == null) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/html",
                    getErrorHtml("Bulunamadı", "Bu ticket bulunamadı."));
        }

        // HTML transcript oluştur
        String html = transcriptManager.generateTranscriptHtml(report);
        return newFixedLengthResponse(Response.Status.OK, "text/html", html);
    }

    private String getErrorHtml(String title, String message) {
        return """
                <!DOCTYPE html>
                <html lang="tr">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>%s - CDiscord</title>
                    <style>
                        * { margin: 0; padding: 0; box-sizing: border-box; }
                        body {
                            font-family: 'Segoe UI', system-ui, sans-serif;
                            background: linear-gradient(135deg, #1a1a2e 0%%, #16213e 50%%, #0f3460 100%%);
                            min-height: 100vh;
                            display: flex;
                            align-items: center;
                            justify-content: center;
                            color: #e4e4e7;
                        }
                        .error-box {
                            background: rgba(255,255,255,0.05);
                            backdrop-filter: blur(10px);
                            border-radius: 16px;
                            padding: 40px;
                            text-align: center;
                            border: 1px solid rgba(239, 68, 68, 0.3);
                            max-width: 400px;
                        }
                        .error-icon {
                            font-size: 4rem;
                            margin-bottom: 16px;
                        }
                        h1 {
                            color: #ef4444;
                            margin-bottom: 12px;
                            font-size: 1.5rem;
                        }
                        p {
                            color: #a1a1aa;
                            line-height: 1.6;
                        }
                    </style>
                </head>
                <body>
                    <div class="error-box">
                        <div class="error-icon">⚠️</div>
                        <h1>%s</h1>
                        <p>%s</p>
                    </div>
                </body>
                </html>
                """.formatted(title, title, message);
    }

    private String getNotFoundHtml() {
        return getErrorHtml("Sayfa Bulunamadı", "Aradığınız sayfa mevcut değil.");
    }

    public void stopServer() {
        stop();
        plugin.getLogger().info("Transcript web sunucusu durduruldu.");
    }
}
