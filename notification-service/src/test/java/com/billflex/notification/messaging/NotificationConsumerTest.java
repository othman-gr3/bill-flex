package com.billflex.notification.messaging;

import com.billflex.notification.messaging.event.NotificationEmailRequestedEvent;
import com.billflex.notification.dto.NotificationEmailDto;
import com.billflex.notification.service.NotificationService;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class NotificationConsumerTest {

    private NotificationEmailRequestedEvent event(NotificationEmailDto dto) {
        return new NotificationEmailRequestedEvent(java.util.UUID.randomUUID(), 1,
                java.time.Instant.now().toString(), "invoice-42", 42L,
                dto.destinataire(), dto.objet(), dto.contenu());
    }

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @Mock
    private NotificationService notificationService;

    @Test
    void unknownVersionDoesNotSendEmail() {
        var unsupported = new NotificationEmailRequestedEvent(java.util.UUID.randomUUID(), 2,
                java.time.Instant.now().toString(), "key", 42L, "test@example.org", "Sujet", "Texte");
        var consumer = new NotificationConsumer(notificationService, validator);
        assertThrows(IllegalArgumentException.class, () -> consumer.recevoir(unsupported, 0, 1L));
        verifyNoInteractions(notificationService);
    }

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void validDto_sendsEmail() {
        NotificationEmailDto dto = new NotificationEmailDto(
                "client@example.com", "Facture n° 42 émise", "Votre facture est disponible.");

        NotificationConsumer notificationConsumer = new NotificationConsumer(notificationService, validator);
        notificationConsumer.recevoir(event(dto), 1, 17L);

        verify(notificationService).envoyerEmail(dto);
    }

    @Test
    void invalidDto_throwsConstraintViolationAndDoesNotSend() {
        NotificationEmailDto dto = new NotificationEmailDto("", "", "");
        NotificationConsumer notificationConsumer = new NotificationConsumer(notificationService, validator);

        assertThrows(ConstraintViolationException.class, () -> notificationConsumer.recevoir(event(dto), 1, 17L));
        verifyNoInteractions(notificationService);
    }
}
