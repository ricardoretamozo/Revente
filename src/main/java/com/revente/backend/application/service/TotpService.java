package com.revente.backend.application.service;

import org.springframework.stereotype.Service;

import dev.samstevens.totp.code.CodeVerifier;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.exceptions.QrGenerationException;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.qr.ZxingPngQrGenerator;
import dev.samstevens.totp.recovery.RecoveryCodeGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import dev.samstevens.totp.util.Utils;

/** Time-based one-time passwords (Google Authenticator, Authy, ...). */
@Service
public class TotpService {

    private final DefaultSecretGenerator secretGenerator = new DefaultSecretGenerator();
    private final CodeVerifier verifier =
            new DefaultCodeVerifier(new DefaultCodeGenerator(), new SystemTimeProvider());
    private final RecoveryCodeGenerator recoveryCodes = new RecoveryCodeGenerator();

    public String newSecret() {
        return secretGenerator.generate();
    }

    public String otpauthUri(String secret, String account) {
        return qrData(secret, account).getUri();
    }

    /** PNG of the QR as a data URI, ready for an <img src>. */
    public String qrImage(String secret, String account) {
        try {
            ZxingPngQrGenerator generator = new ZxingPngQrGenerator();
            return Utils.getDataUriForImage(generator.generate(qrData(secret, account)), generator.getImageMimeType());
        } catch (QrGenerationException e) {
            throw new IllegalStateException("No se pudo generar el QR", e);
        }
    }

    public boolean isValid(String secret, String code) {
        return secret != null && code != null && verifier.isValidCode(secret, code.trim());
    }

    public String[] newRecoveryCodes() {
        return recoveryCodes.generateCodes(8);
    }

    private QrData qrData(String secret, String account) {
        return new QrData.Builder().label(account).secret(secret).issuer("Revente").digits(6).period(30).build();
    }
}
