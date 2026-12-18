package com.fkhrayef.motor;

import com.fkhrayef.motor.Api.ApiException;
import com.fkhrayef.motor.Model.Payment;
import com.fkhrayef.motor.Model.Subscription;
import com.fkhrayef.motor.Repository.*;
import com.fkhrayef.motor.Service.*;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class NotificationTest {
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PaymentService service = new PaymentService(payments, mock(UserRepository.class),
            mock(SubscriptionRepository.class), mock(WhatsAppService.class));
    private static final String BODY = """
            {"secret_token":"fixture","type":"payment_paid","data":{"id":"example","status":"paid"}}
            """;

    @Test void rejectsWrongSecretAndUnconfirmedStatus() {
        ReflectionTestUtils.setField(service, "webhookSecret", "fixture");
        assertThrows(ApiException.class, () -> service.handleWebhook(BODY.replace("fixture","wrong")));
        assertThrows(ApiException.class, () -> service.handleWebhook(BODY.replace("\"paid\"", "\"pending\"")));
        verifyNoInteractions(payments);
    }

    @Test void repeatedEventDoesNotReactivateSubscription() {
        ReflectionTestUtils.setField(service, "webhookSecret", "fixture");
        Payment payment = new Payment();
        payment.setStatus("paid");
        payment.setSubscription(mock(Subscription.class));
        when(payments.findByMoyasarPaymentId("example")).thenReturn(payment);
        service.handleWebhook(BODY);
        verify(payments, never()).save(any());
    }

    @Test void addressesOnlyTheIntendedRecipient() {
        JavaMailSender sender = mock(JavaMailSender.class);
        EmailService email = new EmailService(sender);
        ReflectionTestUtils.setField(email, "fromAddress", "sender@example.invalid");
        email.sendEmail("guest@example.invalid", "Reminder", "Service due");
        verify(sender).send(org.mockito.ArgumentMatchers.<SimpleMailMessage>argThat(message ->
                java.util.Arrays.equals(message.getTo(), new String[]{"guest@example.invalid"})
                        && "Reminder".equals(message.getSubject()) && "Service due".equals(message.getText())));
    }
}
