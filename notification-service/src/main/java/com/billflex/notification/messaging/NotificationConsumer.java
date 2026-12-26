package com.billflex.notification.messaging;

import com.billflex.notification.dto.NotificationEmailDto;
import com.billflex.notification.messaging.event.NotificationEmailRequestedEvent;
import com.billflex.notification.service.NotificationService;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NotificationConsumer {
    private static final Logger log = LoggerFactory.getLogger(NotificationConsumer.class);
    private final NotificationService notificationService;
    private final Validator validator;

    @KafkaListener(topics = "${app.kafka.topic.notification}")
    public void recevoir(@Payload NotificationEmailRequestedEvent event,
                         @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
                         @Header(KafkaHeaders.OFFSET) long offset) {
        log.info("[Kafka] Message reçu eventId={} factureId={} partition={} offset={}",
                event.eventId(), event.commandeId(), partition, offset);
        if (event.eventVersion() != 1) {
            throw new IllegalArgumentException("Version non prise en charge : " + event.eventVersion());
        }
        var dto = new NotificationEmailDto(event.email(), event.sujet(), event.contenu());
        var violations = validator.validate(dto);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException("Événement invalide eventId=" + event.eventId(), violations);
        }
        notificationService.envoyerEmail(dto);
        log.info("[Kafka] E-mail envoyé eventId={} factureId={}", event.eventId(), event.commandeId());
    }
}
