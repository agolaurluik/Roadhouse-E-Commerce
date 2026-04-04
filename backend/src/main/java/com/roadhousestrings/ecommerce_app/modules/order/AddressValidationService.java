package com.roadhousestrings.ecommerce_app.modules.order;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.roadhousestrings.ecommerce_app.modules.order.dto.AddressRequest;
import com.roadhousestrings.ecommerce_app.modules.order.dto.AddressSuggestion;
import com.roadhousestrings.ecommerce_app.modules.order.dto.AddressValidationResponse;

@Service
public class AddressValidationService {
    private static final Logger logger = Logger.getLogger(AddressValidationService.class.getName());

    @Value("${app.maaamet.geocoding.url:https://inaadress.maaamet.ee/inaadress/gazetteer}")
    private String maaametGeocodingUrl;

    @Value("${app.maaamet.geocoding.enabled:true}")
    private boolean maaametEnabled;

    private final RestTemplate restTemplate;

    public AddressValidationService() {
        this.restTemplate = new RestTemplate();
    }

    public AddressValidationResponse validate(AddressRequest address) {
        List<String> warnings = new ArrayList<>();
        boolean valid = true;

        // Basic field validation
        if (isBlank(address.getLine1())) {
            warnings.add("Address line 1 is required");
            valid = false;
        }
        if (isBlank(address.getCity())) {
            warnings.add("City is required");
            valid = false;
        }
        if (isBlank(address.getRegion())) {
            warnings.add("Region is required");
            valid = false;
        }
        if (isBlank(address.getPostalCode())) {
            warnings.add("Postal code is required");
            valid = false;
        }
        if (isBlank(address.getCountry())) {
            warnings.add("Country is required");
            valid = false;
        }

        if (!valid) {
            return new AddressValidationResponse(false, formatAddress(address), warnings);
        }

        // For Estonian addresses, validate against Maa-amet database
        if ("EE".equalsIgnoreCase(address.getCountry()) && maaametEnabled) {
            return validateEstonianAddress(address, warnings);
        }

        // For other countries, return basic validation result
        return new AddressValidationResponse(true, formatAddress(address), warnings);
    }

    private AddressValidationResponse validateEstonianAddress(AddressRequest address, List<String> warnings) {
        try {
            String searchQuery = buildEstonianAddressQuery(address);
            String url = maaametGeocodingUrl + "?address=" + 
                         java.net.URLEncoder.encode(searchQuery, "UTF-8") + 
                         "&features=EHITISHOONE,EHITISAADRESS,TANAV,TALU,KYLA,LIIKLUSSOLK,AADRESS";

            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.getForObject(url, Map.class);

            if (response != null && response.containsKey("addresses")) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> addresses = (List<Map<String, Object>>) response.get("addresses");
                
                if (addresses != null && !addresses.isEmpty()) {
                    // Address found in database
                    Map<String, Object> bestMatch = addresses.get(0);
                    String formattedAddress = (String) bestMatch.get("address");
                    
                    if (addresses.size() > 3) {
                        warnings.add("Multiple addresses found. Please verify the address is correct.");
                    }
                    
                    return new AddressValidationResponse(true, formattedAddress, warnings);
                } else {
                    // Address not found
                    warnings.add("Address not found in Estonian address database. Please double-check the address.");
                    return new AddressValidationResponse(false, formatAddress(address), warnings);
                }
            }
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to validate Estonian address with Maa-amet service", e);
            warnings.add("Address validation service is currently unavailable. Cannot verify Estonian address.");
            // For Estonian addresses, fail-closed: block checkout if validation service is unavailable
            return new AddressValidationResponse(false, formatAddress(address), warnings);
        }

        // Should not reach here, but fallback to invalid if something unexpected happens
        warnings.add("Unexpected error during address validation.");
        return new AddressValidationResponse(false, formatAddress(address), warnings);
    }

    private String buildEstonianAddressQuery(AddressRequest address) {
        StringBuilder query = new StringBuilder();
        
        if (!isBlank(address.getLine1())) {
            query.append(address.getLine1());
        }
        if (!isBlank(address.getLine2())) {
            query.append(" ").append(address.getLine2());
        }
        if (!isBlank(address.getCity())) {
            query.append(", ").append(address.getCity());
        }
        if (!isBlank(address.getRegion())) {
            query.append(", ").append(address.getRegion());
        }
        if (!isBlank(address.getPostalCode())) {
            query.append(" ").append(address.getPostalCode());
        }
        
        return query.toString().trim();
    }

    public List<AddressSuggestion> searchEstonianAddresses(String searchTerm) {
        List<AddressSuggestion> suggestions = new ArrayList<>();
        
        if (!maaametEnabled || isBlank(searchTerm)) {
            return suggestions;
        }

        try {
            String url = maaametGeocodingUrl + "?address=" + 
                         java.net.URLEncoder.encode(searchTerm, "UTF-8") + 
                         "&features=EHITISHOONE,EHITISAADRESS,TANAV,TALU,KYLA,LIIKLUSSOLK,AADRESS";

            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.getForObject(url, Map.class);

            if (response != null && response.containsKey("addresses")) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> addresses = (List<Map<String, Object>>) response.get("addresses");
                
                if (addresses != null) {
                    for (Map<String, Object> addr : addresses) {
                        String fullAddress = (String) addr.get("address");
                        String street = (String) addr.get("taisaadress");
                        String city = (String) addr.get("settlement");
                        String region = (String) addr.get("county");
                        String postalCode = (String) addr.get("zip");
                        
                        Double lat = null;
                        Double lon = null;
                        if (addr.containsKey("x") && addr.containsKey("y")) {
                            try {
                                lon = Double.parseDouble(addr.get("x").toString());
                                lat = Double.parseDouble(addr.get("y").toString());
                            } catch (NumberFormatException e) {
                                // Ignore parsing errors
                            }
                        }
                        
                        suggestions.add(new AddressSuggestion(
                            fullAddress, street, city, region, postalCode, lat, lon
                        ));
                    }
                }
            }
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to search Estonian addresses", e);
        }

        return suggestions;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String formatAddress(AddressRequest address) {
        StringBuilder sb = new StringBuilder();
        if (!isBlank(address.getLine1())) {
            sb.append(address.getLine1());
        }
        if (!isBlank(address.getLine2())) {
            sb.append(", ").append(address.getLine2());
        }
        if (!isBlank(address.getCity())) {
            sb.append(", ").append(address.getCity());
        }
        if (!isBlank(address.getRegion())) {
            sb.append(", ").append(address.getRegion());
        }
        if (!isBlank(address.getPostalCode())) {
            sb.append(" ").append(address.getPostalCode());
        }
        if (!isBlank(address.getCountry())) {
            sb.append(", ").append(address.getCountry());
        }
        return sb.toString();
    }
}
