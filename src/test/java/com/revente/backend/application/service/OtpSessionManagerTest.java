package com.revente.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class OtpSessionManagerTest {

    private static final String PHONE = "+51999888777";

    /** Clock the test can move forward. */
    private static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void session_isAvailableBeforeTtl_andGoneAfter() {
        MutableClock clock = new MutableClock();
        OtpSessionManager manager = new OtpSessionManager(Duration.ofMinutes(5), 5, clock);
        manager.saveSession(PHONE, "S1");

        clock.now = clock.now.plus(Duration.ofMinutes(4));
        assertThat(manager.getSession(PHONE)).isEqualTo("S1");

        clock.now = clock.now.plus(Duration.ofMinutes(2));
        assertThat(manager.getSession(PHONE)).isNull();
    }

    @Test
    void session_isDroppedAfterMaxFailedAttempts() {
        OtpSessionManager manager = new OtpSessionManager(Duration.ofMinutes(5), 3, new MutableClock());
        manager.saveSession(PHONE, "S1");

        manager.registerFailedAttempt(PHONE);
        manager.registerFailedAttempt(PHONE);
        assertThat(manager.getSession(PHONE)).isEqualTo("S1");

        manager.registerFailedAttempt(PHONE);
        assertThat(manager.getSession(PHONE)).isNull();
    }

    @Test
    void newOtp_resetsAttempts() {
        OtpSessionManager manager = new OtpSessionManager(Duration.ofMinutes(5), 2, new MutableClock());
        manager.saveSession(PHONE, "S1");
        manager.registerFailedAttempt(PHONE);
        manager.saveSession(PHONE, "S2");
        manager.registerFailedAttempt(PHONE);

        assertThat(manager.getSession(PHONE)).isEqualTo("S2");
    }
}
