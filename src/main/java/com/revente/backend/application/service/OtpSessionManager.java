package com.revente.backend.application.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Pending OTP sessions (phone -> sessionInfo from the identity provider), kept in memory.
 * Each session expires after a TTL and is discarded after too many wrong codes.
 * Good enough for a single instance; use Redis with TTL if the API ever scales out.
 */
@Service
public class OtpSessionManager {

    private record Session(String info, Instant expiresAt, int failedAttempts) {}

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Duration ttl;
    private final int maxAttempts;
    private final Clock clock;

    @Autowired
    public OtpSessionManager(@Value("${app.otp.ttl-minutes:5}") long ttlMinutes,
            @Value("${app.otp.max-attempts:5}") int maxAttempts) {
        this(Duration.ofMinutes(ttlMinutes), maxAttempts, Clock.systemUTC());
    }

    OtpSessionManager(Duration ttl, int maxAttempts, Clock clock) {
        this.ttl = ttl;
        this.maxAttempts = maxAttempts;
        this.clock = clock;
    }

    public void saveSession(String phone, String sessionInfo) {
        sessions.put(phone, new Session(sessionInfo, clock.instant().plus(ttl), 0));
    }

    /** Returns the session info, or null if there is none or it expired. */
    public String getSession(String phone) {
        Session session = sessions.get(phone);
        if (session == null) {
            return null;
        }
        if (clock.instant().isAfter(session.expiresAt())) {
            sessions.remove(phone);
            return null;
        }
        return session.info();
    }

    /** Counts a wrong code; the session is dropped once the limit is reached. */
    public void registerFailedAttempt(String phone) {
        sessions.computeIfPresent(phone, (key, s) ->
                s.failedAttempts() + 1 >= maxAttempts ? null
                        : new Session(s.info(), s.expiresAt(), s.failedAttempts() + 1));
    }

    public void removeSession(String phone) {
        sessions.remove(phone);
    }
}
