package com.roadhousestrings.ecommerce_app.modules.product.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ProductRequestValidationTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    private ProductRequest validRequest() {
        return new ProductRequest(
                "Guitar",
                "A nice instrument",
                BigDecimal.valueOf(199.99),
                10,
                1L,
                2L,
                "http://example.com/image.jpg",
            BigDecimal.valueOf(149.99),
                BigDecimal.valueOf(3.5),
                "100x30x10",
                null
        );
    }

    @Test
    @DisplayName("Valid ProductRequest passes validation")
    void validProductRequest() {
        Set<ConstraintViolation<ProductRequest>> violations = validator.validate(validRequest());
        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("Name must not be blank")
    void nameMustNotBeBlank() {
        ProductRequest request = new ProductRequest(
                " ",
                "desc",
                BigDecimal.ONE,
                1,
                1L,
                1L,
                null,
            null,
                null,
                null,
                null
        );

        Set<ConstraintViolation<ProductRequest>> violations = validator.validate(request);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("name"));
    }

    @Test
    @DisplayName("Price must be present and non-negative")
    void priceMustBeNonNegative() {
        ProductRequest negativePrice = new ProductRequest(
                "Guitar",
                "desc",
                BigDecimal.valueOf(-1),
                1,
                1L,
                1L,
                null,
            null,
                null,
                null,
                null
        );
        ProductRequest nullPrice = new ProductRequest(
                "Guitar",
                "desc",
                null,
                1,
                1L,
                1L,
                null,
            null,
                null,
                null,
                null
        );

        Set<ConstraintViolation<ProductRequest>> negativeViolations = validator.validate(negativePrice);
        Set<ConstraintViolation<ProductRequest>> nullViolations = validator.validate(nullPrice);

        assertThat(negativeViolations).anyMatch(v -> v.getPropertyPath().toString().equals("price"));
        assertThat(nullViolations).anyMatch(v -> v.getPropertyPath().toString().equals("price"));
    }

    @Test
    @DisplayName("Stock quantity must be present and non-negative")
    void stockMustBeNonNegative() {
        ProductRequest negativeStock = new ProductRequest(
                "Guitar",
                "desc",
                BigDecimal.ONE,
                -5,
                1L,
                1L,
                null,
            null,
                null,
                null,
                null
        );
        ProductRequest nullStock = new ProductRequest(
                "Guitar",
                "desc",
                BigDecimal.ONE,
                null,
                1L,
                1L,
                null,
            null,
                null,
                null,
                null
        );

        Set<ConstraintViolation<ProductRequest>> negativeViolations = validator.validate(negativeStock);
        Set<ConstraintViolation<ProductRequest>> nullViolations = validator.validate(nullStock);

        assertThat(negativeViolations).anyMatch(v -> v.getPropertyPath().toString().equals("stockQuantity"));
        assertThat(nullViolations).anyMatch(v -> v.getPropertyPath().toString().equals("stockQuantity"));
    }

    @Test
    @DisplayName("Brand and category ids must be present")
    void brandAndCategoryMustBePresent() {
        ProductRequest missingIds = new ProductRequest(
                "Guitar",
                "desc",
                BigDecimal.ONE,
                1,
                null,
                null,
                null,
            null,
                null,
                null,
                null
        );

        Set<ConstraintViolation<ProductRequest>> violations = validator.validate(missingIds);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("brandId"));
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("categoryId"));
    }

    @Test
    @DisplayName("Optional fields can be null")
    void optionalFieldsMayBeNull() {
        ProductRequest request = new ProductRequest(
                "Guitar",
                null,
                BigDecimal.ONE,
                1,
                1L,
                1L,
                null,
            null,
                null,
                null,
                null
        );

        Set<ConstraintViolation<ProductRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }
}
