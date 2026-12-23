package com.pulseops.backend.notification;

import com.pulseops.backend.event.IncidentNotificationEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class IncidentNotificationListener {

    private static final Logger log =
            LoggerFactory.getLogger(IncidentNotificationListener.class);

    private final IncidentNotificationDispatcher dispatcher;

    public IncidentNotificationListener(IncidentNotificationDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Async
    @EventListener
    public void handle(IncidentNotificationEvent event) {
        try {
            dispatcher.dispatch(event);
        } catch (Exception exception) {
            log.error(
                    "Notification processing failed for incident {}",
                    event.incidentId(),
                    exception
            );
        }
    }
}
