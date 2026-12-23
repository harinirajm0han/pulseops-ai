package com.pulseops.backend.notification;

import com.pulseops.backend.event.IncidentNotificationEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class IncidentNotificationListenerTest {

    @Mock
    private IncidentNotificationDispatcher dispatcher;

    @InjectMocks
    private IncidentNotificationListener listener;

    @Test
    void shouldDispatchIncidentNotification() {
        IncidentNotificationEvent event = new IncidentNotificationEvent(
                1L,
                "CREATED",
                "Payment API Failure",
                "Payment service unavailable",
                "Payment Service",
                "CRITICAL",
                "OPEN",
                null,
                null,
                LocalDateTime.now()
        );

        listener.handle(event);

        verify(dispatcher).dispatch(event);
    }

    @Test
    void notificationFailureShouldNotPropagate() {
        IncidentNotificationEvent event = new IncidentNotificationEvent(
                2L,
                "CREATED",
                "Database Failure",
                "Database connection unavailable",
                "Database",
                "HIGH",
                "OPEN",
                null,
                null,
                LocalDateTime.now()
        );

        doThrow(new RuntimeException("Slack unavailable"))
                .when(dispatcher)
                .dispatch(event);

        assertDoesNotThrow(() -> listener.handle(event));

        verify(dispatcher).dispatch(event);
    }
}
