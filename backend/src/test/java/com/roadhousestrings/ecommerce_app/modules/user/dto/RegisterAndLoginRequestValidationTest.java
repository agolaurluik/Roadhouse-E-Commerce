package com.roadhousestrings.ecommerce_app.modules.user.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RegisterAndLoginRequestValidationTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    private RegisterRequest validRegisterRequest() {
        RegisterRequest req = new RegisterRequest();
        req.setFirstName("John");
        req.setLastName("Doe");
        req.setEmail("john.doe@example.com");
        req.setPassword("strongPass1");
        req.setPhone("+1234567890");
        req.setRecaptchaToken("token");
        return req;
    }

    private LoginRequest validLoginRequest() {
        LoginRequest req = new LoginRequest();
        req.setEmail("john.doe@example.com");
        req.setPassword("strongPass1");
        req.setTotpCode("123456");
        return req;
    }

    @Test
    @DisplayName("RegisterRequest is valid with all required fields")
    void registerRequestValid() {
        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(validRegisterRequest());
        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("RegisterRequest rejects blank first name")
    void registerRequestBlankFirstName() {
        RegisterRequest req = validRegisterRequest();
        req.setFirstName(" ");

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(req);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("firstName"));
    }

    @Test
    @DisplayName("RegisterRequest enforces first name length")
    void registerRequestShortFirstName() {
        RegisterRequest req = validRegisterRequest();
        req.setFirstName("A");

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(req);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("firstName"));
    }

    @Test
    @DisplayName("RegisterRequest rejects invalid email")
    void registerRequestInvalidEmail() {
        RegisterRequest req = validRegisterRequest();
        req.setEmail("not-an-email");

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(req);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("email"));
    }

    @Test
    @DisplayName("RegisterRequest enforces minimum password length")
    void registerRequestShortPassword() {
        RegisterRequest req = validRegisterRequest();
        req.setPassword("short");

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(req);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("password"));
    }

    @Test
    @DisplayName("LoginRequest is valid with required fields")
    void loginRequestValid() {
        Set<ConstraintViolation<LoginRequest>> violations = validator.validate(validLoginRequest());
        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("LoginRequest rejects blank email")
    void loginRequestBlankEmail() {
        LoginRequest req = validLoginRequest();
        req.setEmail(" ");

        Set<ConstraintViolation<LoginRequest>> violations = validator.validate(req);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("email"));
    }

    @Test
    @DisplayName("LoginRequest rejects malformed email")
    void loginRequestInvalidEmail() {
        LoginRequest req = validLoginRequest();
        req.setEmail("invalid");

        Set<ConstraintViolation<LoginRequest>> violations = validator.validate(req);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("email"));
    }

    @Test
    @DisplayName("LoginRequest rejects blank password")
    void loginRequestBlankPassword() {
        LoginRequest req = validLoginRequest();
        req.setPassword(" ");

        Set<ConstraintViolation<LoginRequest>> violations = validator.validate(req);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("password"));
    }
}
