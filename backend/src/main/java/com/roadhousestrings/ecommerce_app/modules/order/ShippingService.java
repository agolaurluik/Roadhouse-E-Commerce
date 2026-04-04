package com.roadhousestrings.ecommerce_app.modules.order;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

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

    private ShippingOptionResponse toResponse(DeliveryOption option) {
        return new ShippingOptionResponse(
                option.getCode(),
                option.getName(),
                option.getEta(),
                option.getPrice(),
                option.getCurrency());
    }
}
