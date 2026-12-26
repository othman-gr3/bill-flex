package com.billflex.facturation;

import com.billflex.facturation.messaging.NotificationPublisher;
import com.billflex.facturation.messaging.event.NotificationEmailRequestedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationPublisherTest {
    @Mock
    private KafkaTemplate<String, NotificationEmailRequestedEvent> template;

    @Test
    void usesInvoiceIdAsPartitionKeyWithoutWaitingForAcknowledgement() {
        String topic = "notification.email.requested";
        var event = new NotificationEmailRequestedEvent(UUID.randomUUID(), 1, Instant.now().toString(),
                "v7-test", 42L, "test@example.org", "Sujet", "Texte");
        when(template.send(topic, "42", event)).thenReturn(new CompletableFuture<>());
        new NotificationPublisher(template, topic).publier(event);
        verify(template).send(topic, "42", event);
    }
}
