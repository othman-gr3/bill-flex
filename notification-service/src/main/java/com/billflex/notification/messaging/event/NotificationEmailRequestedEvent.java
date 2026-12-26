package com.billflex.notification.messaging.event;

import java.util.UUID;

/** V1 du contrat du TP. commandeId correspond à la facture émise dans Bill-Flex. */
public record NotificationEmailRequestedEvent(
        UUID eventId,
        int eventVersion,
        String occurredAt,
        String correlationId,
        Long commandeId,
        String email,
        String sujet,
        String contenu) {
}
