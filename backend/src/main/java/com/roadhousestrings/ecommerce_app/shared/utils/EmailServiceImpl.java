package com.roadhousestrings.ecommerce_app.shared.utils;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.logging.Logger;

@Service
public class EmailServiceImpl implements EmailService {

    private static final Logger logger = Logger.getLogger(EmailServiceImpl.class.getName());

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${app.mail.from:noreply@example.com}")
    private String fromEmail;

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private TemplateEngine templateEngine;

    @Override
    public void sendEmail(String to, String subject, String body) {
        try {
            // If email is not configured, log and return silently for testing
            if (mailHost == null || mailHost.isBlank()) {
                logger.info("Email service not configured. Would send email to: " + to + " with subject: " + subject);
                return;
            }

            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(to);
            message.setFrom(fromEmail);
            message.setSubject(subject);
            message.setText(body);

            logger.info("Sending email via SMTP host: " + mailHost);
            mailSender.send(message);
            logger.info("Email sent successfully to: " + to);
        } catch (Exception e) {
            logger.severe("Error sending email: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @Override
    public void sendHtmlEmail(String to, String subject, String templateName, Map<String, Object> variables) {
        try {
            if (mailHost == null || mailHost.isBlank()) {
                logger.info("Email service not configured. Would send HTML email to: " + to + " with subject: " + subject);
                return;
            }

            // Process Thymeleaf template
            Context context = new Context();
            context.setVariables(variables);
            String htmlContent = templateEngine.process(templateName, context);

            // Send HTML email
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, false, StandardCharsets.UTF_8.name());
            
            helper.setTo(to);
            helper.setFrom(fromEmail);
            helper.setSubject(subject);
            helper.setText(htmlContent, true); // true indicates HTML content

            logger.info("Sending HTML email via SMTP host: " + mailHost);
            mailSender.send(mimeMessage);
            logger.info("HTML email sent successfully to: " + to);
        } catch (MessagingException e) {
            logger.severe("Error sending HTML email: " + e.getMessage());
            e.printStackTrace();
        } catch (Exception e) {
            logger.severe("Unexpected error sending HTML email: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
