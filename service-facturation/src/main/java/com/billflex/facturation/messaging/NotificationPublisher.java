package com.billflex.facturation.messaging;

import com.billflex.facturation.messaging.event.NotificationEmailRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class NotificationPublisher {
    private static final Logger log = LoggerFactory.getLogger(NotificationPublisher.class);
    private final KafkaTemplate<String, NotificationEmailRequestedEvent> kafka;
    private final String topic;

    public NotificationPublisher(KafkaTemplate<String, NotificationEmailRequestedEvent> kafka,
                                 @Value("${app.kafka.topic.notification}") String topic) {
        this.kafka = kafka;
        this.topic = topic;
    }

    public void publier(NotificationEmailRequestedEvent event) {
        kafka.send(topic, event.commandeId().toString(), event).whenComplete((result, error) -> {
            if (error != null) {
                log.error("[Kafka] Publication impossible eventId={} factureId={}",
                        event.eventId(), event.commandeId(), error);
                return;
            }
            var metadata = result.getRecordMetadata();
            log.info("[Kafka] Message publié topic={} eventId={} factureId={} partition={} offset={}",
                    metadata.topic(), event.eventId(), event.commandeId(), metadata.partition(), metadata.offset());
        });
    }
}
