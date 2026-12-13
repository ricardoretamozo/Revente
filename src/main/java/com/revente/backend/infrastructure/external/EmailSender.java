package com.revente.backend.infrastructure.external;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Sends transactional emails through Resend's HTTP API (free tier).
 * Without an API key it only logs the message, which is enough for dev and the demo.
 */
@Service
public class EmailSender {

    private static final Logger log = LoggerFactory.getLogger(EmailSender.class);

    private final String apiKey;
    private final String from;
    private final RestClient http = RestClient.create("https://api.resend.com");

    public EmailSender(@Value("${app.email.resend-api-key:}") String apiKey,
            @Value("${app.email.from}") String from) {
        this.apiKey = apiKey;
        this.from = from;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public void send(String to, String subject, String text) {
        if (!isConfigured()) {
            log.info("Email (not sent, RESEND_API_KEY missing) to={} subject={}", to, subject);
            return;
        }
        http.post().uri("/emails")
                .header("Authorization", "Bearer " + apiKey)
                .body(Map.of("from", from, "to", to, "subject", subject, "text", text))
                .retrieve()
                .toBodilessEntity();
    }
}
