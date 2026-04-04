package com.roadhousestrings.ecommerce_app.shared.utils;

import java.util.Map;

public interface EmailService {
    void sendEmail(String to, String subject, String body);
    
    void sendHtmlEmail(String to, String subject, String templateName, Map<String, Object> variables);
}
