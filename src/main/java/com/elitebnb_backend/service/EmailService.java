package com.elitebnb_backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final String brevoApiKey;
    private final String brevoApiUrl;
    private final RestTemplate restTemplate;

    public EmailService(
            @Value("${brevo.api.key}") String brevoApiKey,
            @Value("${brevo.api.url}") String brevoApiUrl
    ) {
        this.brevoApiKey = brevoApiKey;
        this.brevoApiUrl = brevoApiUrl;
        this.restTemplate = new RestTemplate();
    }

    public void sendVerificationCode(
            String email,
            String code
    ) {

        String html = """
                <div style="font-family: Arial, sans-serif;">
                    <h2>Verify your EliteBNB account</h2>

                    <p>Welcome to EliteBNB!</p>

                    <p>Your verification code is:</p>

                    <h1 style="letter-spacing: 6px;">
                        %s
                    </h1>

                    <p>This code expires in 10 minutes.</p>

                    <p>
                        If you did not create this account,
                        you can ignore this email.
                    </p>
                </div>
                """.formatted(code);

        send(email, "Verify your EliteBNB account", html);
    }

    public void sendPasswordResetCode(
            String email,
            String code
    ) {

        String html = """
                <div style="font-family: Arial, sans-serif;">
                    <h2>Reset your EliteBNB password</h2>

                    <p>We received a request to reset your password.</p>

                    <p>Your reset code is:</p>

                    <h1 style="letter-spacing: 6px;">
                        %s
                    </h1>

                    <p>This code expires in 15 minutes.</p>

                    <p>
                        If you did not request a password reset,
                        you can ignore this email. Your password will not change.
                    </p>
                </div>
                """.formatted(code);

        send(email, "Reset your EliteBNB password", html);
    }

    private void send(
            String email,
            String subject,
            String html
    ) {

        HttpHeaders headers = new HttpHeaders();

        headers.setContentType(
                MediaType.APPLICATION_JSON
        );

        headers.set(
                "api-key",
                brevoApiKey
        );

        Map<String, Object> sender = Map.of(
                "name", "EliteBNB",
                "email", "habeeboreoluwa12@gmail.com"
        );

        Map<String, Object> recipient = Map.of(
                "email", email
        );

        Map<String, Object> body = Map.of(
                "sender", sender,
                "to", List.of(recipient),
                "subject", subject,
                "htmlContent", html
        );

        HttpEntity<Map<String, Object>> request =
                new HttpEntity<>(
                        body,
                        headers
                );

        try {
            ResponseEntity<String> response = restTemplate.postForEntity(
                    brevoApiUrl,
                    request,
                    String.class
            );

            log.info(
                    "Brevo accepted email '{}' to {}: {} {}",
                    subject,
                    email,
                    response.getStatusCode(),
                    response.getBody()
            );
        } catch (RestClientResponseException e) {
            log.error(
                    "Brevo rejected email '{}' to {}: {} {}",
                    subject,
                    email,
                    e.getStatusCode(),
                    e.getResponseBodyAsString()
            );
            throw new RuntimeException("We couldn't send the email. Please try again later.");
        } catch (RestClientException e) {
            log.error("Could not reach Brevo to send '{}' to {}", subject, email, e);
            throw new RuntimeException("We couldn't send the email. Please try again later.");
        }
    }
}