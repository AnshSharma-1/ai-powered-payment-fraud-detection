package com.ansh.fraud_detection.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.ansh.fraud_detection.ai.FraudAiClient;
import com.ansh.fraud_detection.entity.Payment;
import com.ansh.fraud_detection.entity.PaymentStatus;
import com.ansh.fraud_detection.repository.PaymentAuditRepository;
import com.ansh.fraud_detection.repository.PaymentRepository;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class PaymentServiceTest {
    private PaymentRepository payments;
    private PaymentAuditRepository audits;
    private FraudAiClient ai;
    private PaymentService service;

    @BeforeEach
    void setUp() {
        payments = mock(PaymentRepository.class);
        audits = mock(PaymentAuditRepository.class);
        ai = mock(FraudAiClient.class);
        TransactionTemplate transactions = mock(TransactionTemplate.class);
        when(transactions.execute(any())).thenAnswer(this::runTransactionCallback);
        service = new PaymentService(payments, ai, audits, transactions);
        authenticate("customer", "ROLE_CUSTOMER");
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsPaymentAndRecordsCreationAudit() {
        Payment payment = payment("key-1");
        when(payments.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(ai.predictFraud(anyDouble(), anyInt(), anyInt()))
                .thenReturn(Map.of("fraudPrediction", 0, "fraudProbability", 0.1));
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.createPayment(payment);

        assertEquals("PENDING", response.status());
        assertEquals("LOW", response.riskLevel());
        assertEquals("customer", payment.getCreatedBy());
        verify(audits).save(argThat(audit -> audit.getOldStatus() == null
                && "PENDING".equals(audit.getNewStatus())
                && "customer".equals(audit.getChangedBy())));
    }

    @Test
    void returnsOriginalPaymentForMatchingIdempotentRetryWithoutCallingAi() {
        Payment existing = payment("key-1");
        existing.setCreatedBy("customer");
        existing.setStatus(PaymentStatus.PENDING);
        existing.setFraudPrediction(0);
        existing.setFraudProbability(0.1);
        when(payments.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        var response = service.createPayment(payment("key-1"));

        assertEquals("PENDING", response.status());
        verifyNoInteractions(ai, audits);
        verify(payments, never()).saveAndFlush(any());
    }

    @Test
    void rejectsIdempotencyKeyOwnedByAnotherCustomer() {
        Payment existing = payment("key-1");
        existing.setCreatedBy("someone-else");
        when(payments.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        assertThrows(IllegalArgumentException.class, () -> service.createPayment(payment("key-1")));
        verifyNoInteractions(ai, audits);
    }

    @Test
    void leavesPaymentUnpersistedWhenAiIsUnavailable() {
        when(payments.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(ai.predictFraud(anyDouble(), anyInt(), anyInt()))
                .thenThrow(new RuntimeException("AI unavailable"));

        assertThrows(RuntimeException.class, () -> service.createPayment(payment("key-1")));
        verify(payments, never()).saveAndFlush(any());
        verifyNoInteractions(audits);
    }

    @Test
    void reviewerApprovesLockedPendingPaymentAndRecordsAudit() {
        authenticate("reviewer", "ROLE_REVIEWER");
        Payment payment = payment("key-1");
        payment.setStatus(PaymentStatus.PENDING);
        when(payments.findByIdForUpdate(42L)).thenReturn(Optional.of(payment));
        when(payments.save(payment)).thenReturn(payment);

        var response = service.approvePayment(42L);

        assertEquals("APPROVED", response.status());
        verify(payments).findByIdForUpdate(42L);
        verify(audits).save(argThat(audit -> "PENDING".equals(audit.getOldStatus())
                && "APPROVED".equals(audit.getNewStatus())
                && "reviewer".equals(audit.getChangedBy())));
    }

    private Object runTransactionCallback(InvocationOnMock invocation) {
        TransactionCallback<?> callback = invocation.getArgument(0);
        return callback.doInTransaction(null);
    }

    private static Payment payment(String key) {
        Payment payment = new Payment();
        payment.setAmount(new BigDecimal("12.50"));
        payment.setCurrency("INR");
        payment.setSender("Alice");
        payment.setReceiver("Bob");
        payment.setIdempotencyKey(key);
        return payment;
    }

    private static void authenticate(String username, String authority) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, null,
                        java.util.List.of(new SimpleGrantedAuthority(authority))));
    }
}
