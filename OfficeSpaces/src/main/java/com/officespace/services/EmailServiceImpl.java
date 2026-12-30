package com.officespace.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailServiceImpl {

    @Autowired
    private JavaMailSender mailSender;

    @org.springframework.beans.factory.annotation.Value("${demo.mail-provider:${MAIL_PROVIDER:smtp}}")
    private String provider;
    @org.springframework.beans.factory.annotation.Value("${BREVO_API_KEY:}")
    private String apiKey;
    @org.springframework.beans.factory.annotation.Value("${BREVO_SENDER_EMAIL:}")
    private String sender;
    private org.springframework.web.client.RestClient http = DemoHttp.client();

    public void sendEmail(String to, String subject, String body) {

        if ("brevo".equalsIgnoreCase(provider)) {
            if (apiKey.isBlank() || sender.isBlank()) throw new IllegalStateException("Email unavailable");
            try {
                http.post().uri("https://api.brevo.com/v3/smtp/email")
                    .header("api-key", apiKey)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of("sender", java.util.Map.of("email", sender),
                        "to", java.util.List.of(java.util.Map.of("email", to)),
                        "subject", subject, "textContent", body))
                    .retrieve().toBodilessEntity();
            } catch (org.springframework.web.client.RestClientException ex) {
                throw new IllegalStateException("Email delivery failed");
            }
            return;
        }
        if (!"smtp".equalsIgnoreCase(provider)) throw new IllegalStateException("Unknown email provider");
        SimpleMailMessage message = new SimpleMailMessage();

        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);

        mailSender.send(message);
    }
}