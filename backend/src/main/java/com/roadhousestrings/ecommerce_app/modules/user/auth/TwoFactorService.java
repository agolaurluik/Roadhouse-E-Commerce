package com.roadhousestrings.ecommerce_app.modules.user.auth;

import org.springframework.stereotype.Service;
import dev.samstevens.totp.code.CodeGenerator;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.code.CodeVerifier;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.time.SystemTimeProvider;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.qr.QrGenerator;
import dev.samstevens.totp.qr.ZxingPngQrGenerator;
import dev.samstevens.totp.util.Utils;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

@Service
public class TwoFactorService {

    private final SecretGenerator secretGenerator = new DefaultSecretGenerator(); // 32 chars
    private final CodeGenerator codeGenerator = new DefaultCodeGenerator(HashingAlgorithm.SHA1, 6); // 6 digits, 30s
    private final CodeVerifier verifier = new DefaultCodeVerifier(codeGenerator, new SystemTimeProvider());
    private final QrGenerator qrGenerator = new ZxingPngQrGenerator();

    public String generateSecret() {
        return secretGenerator.generate();
    }

    public String generateQrDataUri(String issuer, String accountLabel, String secret) throws Exception {
        QrData data = new QrData.Builder()
                .label(accountLabel)   // e.g., user email
                .secret(secret)
                .issuer(issuer)        // e.g., your app name
                .algorithm(HashingAlgorithm.SHA1)
                .digits(6)
                .period(30)
                .build();
        byte[] imageData = qrGenerator.generate(data);
        return Utils.getDataUriForImage(imageData, qrGenerator.getImageMimeType());
    }

    public boolean verifyCode(String secret, String code) {
        // allow default +/-1 time step; adjust if needed:
        // ((DefaultCodeVerifier) verifier).setAllowedTimePeriodDiscrepancy(1);
        return verifier.isValidCode(secret, code);
    }

    /**
     * Generates a list of backup codes (8-character alphanumeric codes)
     * @param count Number of backup codes to generate (default: 10)
     * @return List of plain-text backup codes
     */
    public List<String> generateBackupCodes(int count) {
        SecureRandom random = new SecureRandom();
        List<String> codes = new ArrayList<>();
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        
        for (int i = 0; i < count; i++) {
            StringBuilder code = new StringBuilder();
            for (int j = 0; j < 8; j++) {
                code.append(chars.charAt(random.nextInt(chars.length())));
            }
            // Format as XXXX-XXXX for readability
            String formatted = code.substring(0, 4) + "-" + code.substring(4, 8);
            codes.add(formatted);
        }
        
        return codes;
    }
}