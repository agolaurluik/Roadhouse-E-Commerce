package com.roadhousestrings.ecommerce_app.modules.order.dto;

public class AddressSuggestion {
    private String fullAddress;
    private String street;
    private String city;
    private String region;
    private String postalCode;
    private Double latitude;
    private Double longitude;

    public AddressSuggestion() {}

    public AddressSuggestion(String fullAddress, String street, String city, String region, 
                            String postalCode, Double latitude, Double longitude) {
        this.fullAddress = fullAddress;
        this.street = street;
        this.city = city;
        this.region = region;
        this.postalCode = postalCode;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getFullAddress() {
        return fullAddress;
    }

    public void setFullAddress(String fullAddress) {
        this.fullAddress = fullAddress;
    }

    public String getStreet() {
        return street;
    }

    public void setStreet(String street) {
        this.street = street;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public void setPostalCode(String postalCode) {
        this.postalCode = postalCode;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }
}
