package com.revente.backend.infrastructure.external;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.revente.backend.infrastructure.exception.custom.AuthenticationFailedException;

/** Verifies the ID token the frontend gets from "Sign in with Google". */
@Service
public class GoogleTokenVerifier {

    public record GoogleUser(String email, String name, String picture) {}

    private final String clientId;
    private final GoogleIdTokenVerifier verifier;

    public GoogleTokenVerifier(@Value("${app.google.client-id:}") String clientId) {
        this.clientId = clientId;
        this.verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(List.of(clientId))
                .build();
    }

    public GoogleUser verify(String idToken) {
        if (clientId == null || clientId.isBlank()) {
            throw new AuthenticationFailedException("El login con Google no está configurado (GOOGLE_CLIENT_ID)");
        }
        GoogleIdToken token;
        try {
            token = verifier.verify(idToken);
        } catch (Exception e) {
            token = null;
        }
        if (token == null || !Boolean.TRUE.equals(token.getPayload().getEmailVerified())) {
            throw new AuthenticationFailedException("Token de Google inválido");
        }
        GoogleIdToken.Payload p = token.getPayload();
        return new GoogleUser(p.getEmail(), (String) p.get("name"), (String) p.get("picture"));
    }
}
