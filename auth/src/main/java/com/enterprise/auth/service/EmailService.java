package com.enterprise.auth.service;

import com.enterprise.auth.config.properties.AppProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.Map;

/**
 * Service for sending emails using Thymeleaf templates.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final AppProperties appProperties;

    /**
     * Send email verification email.
     *
     * @param to Recipient email
     * @param firstName User's first name
     * @param verificationToken Verification token
     */
    @Async("emailExecutor")
    public void sendVerificationEmail(String to, String firstName, String verificationToken) {
        String verificationUrl = appProperties.getBaseUrl() + "/api/v1/auth/verify-email?token=" + verificationToken;
        
        Map<String, Object> variables = Map.of(
                "firstName", firstName,
                "verificationUrl", verificationUrl,
                "appName", appProperties.getName(),
                "expirationHours", 24
        );
        
        sendTemplatedEmail(to, "Verify your email address", "email/verification", variables);
        log.info("Verification email sent to: {}", to);
    }

    /**
     * Send password reset email.
     *
     * @param to Recipient email
     * @param firstName User's first name
     * @param resetToken Password reset token
     */
    @Async("emailExecutor")
    public void sendPasswordResetEmail(String to, String firstName, String resetToken) {
        String resetUrl = appProperties.getBaseUrl() + "/reset-password?token=" + resetToken;
        
        Map<String, Object> variables = Map.of(
                "firstName", firstName,
                "resetUrl", resetUrl,
                "appName", appProperties.getName(),
                "expirationMinutes", 30
        );
        
        sendTemplatedEmail(to, "Reset your password", "email/password-reset", variables);
        log.info("Password reset email sent to: {}", to);
    }

    /**
     * Send password changed notification.
     *
     * @param to Recipient email
     * @param firstName User's first name
     */
    @Async("emailExecutor")
    public void sendPasswordChangedEmail(String to, String firstName) {
        Map<String, Object> variables = Map.of(
                "firstName", firstName,
                "appName", appProperties.getName(),
                "supportEmail", "support@" + appProperties.getName().toLowerCase().replace(" ", "") + ".com"
        );
        
        sendTemplatedEmail(to, "Your password has been changed", "email/password-changed", variables);
        log.info("Password changed notification sent to: {}", to);
    }

    /**
     * Send new device login notification.
     *
     * @param to Recipient email
     * @param firstName User's first name
     * @param deviceName Device name
     * @param ipAddress Login IP address
     * @param location Approximate location
     */
    @Async("emailExecutor")
    public void sendNewDeviceLoginEmail(String to, String firstName, String deviceName, 
                                         String ipAddress, String location) {
        Map<String, Object> variables = Map.of(
                "firstName", firstName,
                "deviceName", deviceName,
                "ipAddress", ipAddress,
                "location", location != null ? location : "Unknown",
                "appName", appProperties.getName()
        );
        
        sendTemplatedEmail(to, "New device login detected", "email/new-device-login", variables);
        log.info("New device login notification sent to: {}", to);
    }

    /**
     * Send account locked notification.
     *
     * @param to Recipient email
     * @param firstName User's first name
     * @param lockDurationMinutes Lock duration in minutes
     */
    @Async("emailExecutor")
    public void sendAccountLockedEmail(String to, String firstName, int lockDurationMinutes) {
        Map<String, Object> variables = Map.of(
                "firstName", firstName,
                "lockDuration", lockDurationMinutes,
                "appName", appProperties.getName()
        );
        
        sendTemplatedEmail(to, "Account locked - Security Alert", "email/account-locked", variables);
        log.info("Account locked notification sent to: {}", to);
    }

    /**
     * Send templated email.
     *
     * @param to Recipient email
     * @param subject Email subject
     * @param templateName Template name (without extension)
     * @param variables Template variables
     */
    private void sendTemplatedEmail(String to, String subject, String templateName, 
                                     Map<String, Object> variables) {
        try {
            Context context = new Context();
            context.setVariables(variables);
            
            String htmlContent = templateEngine.process(templateName, context);
            
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            
            helper.setFrom(appProperties.getMailFrom());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            
            mailSender.send(message);
            
        } catch (MessagingException e) {
            log.error("Failed to send email to {}: {}", to, e.getMessage());
            throw new RuntimeException("Failed to send email", e);
        }
    }

    /**
     * Send plain text email.
     *
     * @param to Recipient email
     * @param subject Email subject
     * @param body Email body
     */
    @Async("emailExecutor")
    public void sendPlainEmail(String to, String subject, String body) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            
            helper.setFrom(appProperties.getMailFrom());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, false);
            
            mailSender.send(message);
            log.info("Plain email sent to: {}", to);
            
        } catch (MessagingException e) {
            log.error("Failed to send email to {}: {}", to, e.getMessage());
            throw new RuntimeException("Failed to send email", e);
        }
    }
}
