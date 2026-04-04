package com.roadhousestrings.ecommerce_app.modules.user.dto;

import java.util.List;

public record Enable2faResponse(String secret, String qrDataUri, List<String> backupCodes) {}