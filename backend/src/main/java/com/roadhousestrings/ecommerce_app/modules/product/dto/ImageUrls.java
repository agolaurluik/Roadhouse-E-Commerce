package com.roadhousestrings.ecommerce_app.modules.product.dto;

public record ImageUrls(
    String thumbnail,
    String medium,
    String large
) {
    public static ImageUrls from(String baseFilename, String baseUrl) {
        if (baseFilename == null || baseFilename.isBlank()) {
            return new ImageUrls(null, null, null);
        }
        
        // Extract extension from baseFilename if present, default to png
        String ext = "png";
        if (baseFilename.contains(".")) {
            ext = baseFilename.substring(baseFilename.lastIndexOf(".") + 1);
            baseFilename = baseFilename.substring(0, baseFilename.lastIndexOf("."));
        }
        
        return new ImageUrls(
            baseUrl + "/" + baseFilename + "_thumb." + ext,
            baseUrl + "/" + baseFilename + "_medium." + ext,
            baseUrl + "/" + baseFilename + "_large." + ext
        );
    }
}
