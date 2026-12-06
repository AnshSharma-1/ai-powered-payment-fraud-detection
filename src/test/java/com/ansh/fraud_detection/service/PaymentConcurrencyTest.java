package com.ansh.fraud_detection.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ansh.fraud_detection.ai.FraudAiClient;
import com.ansh.fraud_detection.dto.PaymentResponse;
import com.ansh.fraud_detection.entity.Payment;
import com.ansh.fraud_detection.repository.PaymentAuditRepository;
import com.ansh.fraud_detection.repository.PaymentRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class PaymentConcurrencyTest {
    @Autowired private PaymentRepository payments;
    @Autowired private PaymentAuditRepository audits;
    @Autowired private PlatformTransactionManager transactionManager;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    @AfterEach
    void shutDown() {
        executor.shutdownNow();
        SecurityContextHolder.clearContext();
    }

    @Test
    void simultaneousMatchingIdempotencyRequestsCreateOnePayment() throws Exception {
        FraudAiClient ai = mock(FraudAiClient.class);
        when(ai.predictFraud(anyDouble(), anyInt(), anyInt()))
                .thenReturn(Map.of("fraudPrediction", 0, "fraudProbability", 0.1));
        PaymentService service = new PaymentService(
                payments, ai, audits, new TransactionTemplate(transactionManager));
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<PaymentResponse>> results = List.of(
                executor.submit(create(service, ready, start)),
                executor.submit(create(service, ready, start)));
        ready.await();
        start.countDown();

        PaymentResponse first = results.get(0).get();
        PaymentResponse second = results.get(1).get();
        assertEquals(first.id(), second.id());
        assertEquals(1, payments.count());
        assertEquals(1, audits.count());
    }

    private static Callable<PaymentResponse> create(PaymentService service,
            CountDownLatch ready, CountDownLatch start) {
        return () -> {
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken("customer", null,
                            List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))));
            ready.countDown();
            start.await();
            Payment payment = new Payment();
            payment.setAmount(new BigDecimal("12.50"));
            payment.setCurrency("INR");
            payment.setSender("Alice");
            payment.setReceiver("Bob");
            payment.setIdempotencyKey("same-key");
            return service.createPayment(payment);
        };
    }
}
