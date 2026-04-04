package com.roadhousestrings.ecommerce_app.shared.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;

@Service
public class RecaptchaService {

    private static final String RECAPTCHA_VERIFY_URL = "https://www.google.com/recaptcha/api/siteverify";
    private static final double RECAPTCHA_THRESHOLD = 0.5; // Minimum score for v3; v2 doesn't use score

    @Value("${recaptcha.secret-key}")
    private String recaptchaSecretKey;

    @Value("${recaptcha.enabled:true}")
    private boolean recaptchaEnabled;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public RecaptchaService(RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Verify reCAPTCHA token with Google's verification endpoint.
     * For v2 (checkbox), success means the user completed the challenge.
     * 
     * @param token The reCAPTCHA token from the frontend
     * @return true if verification succeeds, false otherwise
     * @throws IllegalArgumentException if token is missing or invalid
     */
    public boolean verifyToken(String token) throws IllegalArgumentException {
        if (!recaptchaEnabled) {
            // Allow local/testing callers (e.g., Postman) to bypass reCAPTCHA when explicitly disabled
            return true;
        }

        if (token == null || token.trim().isEmpty()) {
            throw new IllegalArgumentException("reCAPTCHA token is missing");
        }

        try {
            // Build the verification request
            String verifyUrl = RECAPTCHA_VERIFY_URL + "?secret=" + recaptchaSecretKey + "&response=" + token;
            
            // Call Google's API
            String response = restTemplate.postForObject(verifyUrl, null, String.class);
            
            if (response == null) {
                return false;
            }
            
            // Parse the response JSON
            JsonNode root = objectMapper.readTree(response);
            boolean success = root.path("success").asBoolean(false);
            
            // Log the response for debugging (optional)
            System.out.println("reCAPTCHA verification response: " + response);
            
            return success;
        } catch (IOException e) {
            System.err.println("Error verifying reCAPTCHA token: " + e.getMessage());
            return false;
        } catch (Exception e) {
            System.err.println("Unexpected error during reCAPTCHA verification: " + e.getMessage());
            return false;
        }
    }

    public boolean isRecaptchaEnabled() {
        return recaptchaEnabled;
    }
}
