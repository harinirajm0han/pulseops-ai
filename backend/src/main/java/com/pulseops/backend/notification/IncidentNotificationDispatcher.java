package com.pulseops.backend.notification;

import com.pulseops.backend.event.IncidentNotificationEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.util.Map;

@Service
public class IncidentNotificationDispatcher {

    private static final Logger log =
            LoggerFactory.getLogger(IncidentNotificationDispatcher.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final RestClient restClient = RestClient.create();

    @Value("${pulseops.notifications.email.enabled:false}")
    private boolean emailEnabled;

    @Value("${pulseops.notifications.email.from:no-reply@pulseops.local}")
    private String emailFrom;

    @Value("${pulseops.notifications.email.recipients:}")
    private String emailRecipients;

    @Value("${pulseops.notifications.slack.enabled:false}")
    private boolean slackEnabled;

    @Value("${pulseops.notifications.slack.webhook-url:}")
    private String slackWebhookUrl;

    public IncidentNotificationDispatcher(ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.mailSenderProvider = mailSenderProvider;
    }

    public void dispatch(IncidentNotificationEvent event) {
        if (emailEnabled) {
            try {
                sendEmail(event);
            } catch (Exception exception) {
                log.error(
                        "Email notification failed for incident {}",
                        event.incidentId(),
                        exception
                );
            }
        }

        if (slackEnabled) {
            try {
                sendSlackNotification(event);
            } catch (Exception exception) {
                log.error(
                        "Slack notification failed for incident {}",
                        event.incidentId(),
                        exception
                );
            }
        }
    }

    private void sendEmail(IncidentNotificationEvent event) {
        String[] recipients = Arrays.stream(emailRecipients.split(","))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .toArray(String[]::new);

        if (recipients.length == 0) {
            log.warn("Email notifications enabled but no recipients configured");
            return;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.warn("Email notifications enabled but SMTP is unavailable");
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(emailFrom);
        message.setTo(recipients);
        message.setSubject(
                "[PulseOps] " + event.eventType()
                        + " - " + event.severity()
                        + " - INC-" + event.incidentId()
        );
        message.setText(buildMessage(event));

        mailSender.send(message);
        log.info("Email notification sent for incident {}", event.incidentId());
    }

    private void sendSlackNotification(IncidentNotificationEvent event) {
        if (slackWebhookUrl == null || slackWebhookUrl.isBlank()) {
            log.warn("Slack notifications enabled but webhook is missing");
            return;
        }

        restClient.post()
                .uri(slackWebhookUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("text", buildMessage(event)))
                .retrieve()
                .toBodilessEntity();

        log.info("Slack notification sent for incident {}", event.incidentId());
    }

    private String buildMessage(IncidentNotificationEvent event) {
        StringBuilder message = new StringBuilder();
        message.append("PulseOps AI - Incident Notification\n\n");
        message.append("Event: ").append(event.eventType()).append("\n");
        message.append("Incident ID: INC-").append(event.incidentId()).append("\n");
        message.append("Title: ").append(event.title()).append("\n");
        message.append("Service: ").append(event.affectedService()).append("\n");
        message.append("Severity: ").append(event.severity()).append("\n");
        message.append("Status: ").append(event.status()).append("\n");

        if ("UPDATED".equals(event.eventType())) {
            message.append("\nPrevious severity: ")
                    .append(event.previousSeverity()).append("\n");
            message.append("Previous status: ")
                    .append(event.previousStatus()).append("\n");
        }

        message.append("\nDescription:\n").append(event.description());
        return message.toString();
    }
}
