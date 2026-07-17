package com.roadhousestrings.ecommerce_app.modules.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.roadhousestrings.ecommerce_app.modules.order.dto.DeliveryOptionUpsertRequest;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ShippingOptionResponse;

@Service
public class ShippingService {

    private final DeliveryOptionRepository deliveryOptionRepository;

    public ShippingService(DeliveryOptionRepository deliveryOptionRepository) {
        this.deliveryOptionRepository = deliveryOptionRepository;
    }

    public List<ShippingOptionResponse> listOptions() {
        return deliveryOptionRepository.findByActiveTrue().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public ShippingOptionResponse getOption(String id) {
        DeliveryOption option = deliveryOptionRepository.findByCode(id)
                .orElseThrow(() -> new IllegalArgumentException("Unknown shipping option: " + id));
        if (!option.isActive()) {
            throw new IllegalArgumentException("Shipping option is not available: " + id);
        }
        return toResponse(option);
    }

    public List<ShippingOptionResponse> listAllOptions() {
        return deliveryOptionRepository.findAll().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public ShippingOptionResponse upsertOption(String code, DeliveryOptionUpsertRequest request) {
        String normalizedCode = normalizeCode(code);

        DeliveryOption option = deliveryOptionRepository.findByCode(normalizedCode)
                .orElseGet(DeliveryOption::new);

        option.setCode(normalizedCode);
        option.setName(normalizeText(request.getName(), "Delivery option name"));
        option.setEta(normalizeText(request.getEta(), "Delivery option ETA"));
        option.setPrice(normalizePrice(request.getPrice()));
        option.setCurrency(normalizeCurrency(request.getCurrency()));
        option.setActive(true);

        DeliveryOption saved = deliveryOptionRepository.save(option);
        return toResponse(saved);
    }

    public ShippingOptionResponse upsertOption(DeliveryOptionUpsertRequest request) {
        return upsertOption(request.getId(), request);
    }

    public void deleteOption(String code) {
        String normalizedCode = normalizeCode(code);
        DeliveryOption option = deliveryOptionRepository.findByCode(normalizedCode)
                .orElseThrow(() -> new IllegalArgumentException("Unknown shipping option: " + code));

        Long optionId = option.getId();
        if (optionId == null) {
            throw new IllegalArgumentException("Delivery option is missing id: " + code);
        }
        deliveryOptionRepository.deleteById(optionId);
    }

    private ShippingOptionResponse toResponse(DeliveryOption option) {
        return new ShippingOptionResponse(
                option.getCode(),
                option.getName(),
                option.getEta(),
                option.getPrice(),
                option.getCurrency());
    }

    private String normalizeCode(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Delivery option id is required");
        }
        return value.trim();
    }

    private String normalizeText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        return value.trim();
    }

    private BigDecimal normalizePrice(BigDecimal value) {
        if (value == null) {
            throw new IllegalArgumentException("Delivery option price is required");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Delivery option price must be 0 or greater");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private String normalizeCurrency(String value) {
        if (value == null || value.isBlank()) {
            return "EUR";
        }
        return value.trim().toUpperCase();
    }
}
