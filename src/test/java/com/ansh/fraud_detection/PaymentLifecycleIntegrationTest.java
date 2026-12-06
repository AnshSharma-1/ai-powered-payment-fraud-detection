package com.ansh.fraud_detection;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ansh.fraud_detection.entity.Payment;
import com.ansh.fraud_detection.entity.PaymentAudit;
import com.ansh.fraud_detection.entity.PaymentStatus;
import com.ansh.fraud_detection.repository.PaymentAuditRepository;
import com.ansh.fraud_detection.repository.PaymentRepository;
import com.ansh.fraud_detection.security.AppUserRepository;
import com.ansh.fraud_detection.security.UserService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentLifecycleIntegrationTest {

    private static final String PASSWORD = "StrongPass1!";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserService userService;
    @Autowired private AppUserRepository userRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private PaymentAuditRepository auditRepository;

    @BeforeEach
    void setUp() {
        auditRepository.deleteAll();
        paymentRepository.deleteAll();
        userRepository.deleteAll();
        userService.registerUser("lifecycle_customer", PASSWORD, "CUSTOMER");
        userService.registerUser("lifecycle_reviewer", PASSWORD, "REVIEWER");
    }

    @Test
    void reviewerCanRejectUnderReviewPaymentAndAuditCapturesReviewer() throws Exception {
        Payment payment = savePayment(PaymentStatus.UNDER_REVIEW);

        mockMvc.perform(patch("/api/payments/{id}/reject", payment.getId())
                        .header("Authorization", "Bearer " + login("lifecycle_reviewer")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        List<PaymentAudit> history = auditRepository
                .findByPaymentIdOrderByChangedAtDesc(payment.getId());

        org.junit.jupiter.api.Assertions.assertEquals(1, history.size());
        org.junit.jupiter.api.Assertions.assertEquals("UNDER_REVIEW", history.get(0).getOldStatus());
        org.junit.jupiter.api.Assertions.assertEquals("REJECTED", history.get(0).getNewStatus());
        org.junit.jupiter.api.Assertions.assertEquals("lifecycle_reviewer", history.get(0).getChangedBy());
        org.junit.jupiter.api.Assertions.assertNotNull(history.get(0).getChangedAt());
    }

    @Test
    void rejectedPaymentCannotBeApprovedOrRejectedAgain() throws Exception {
        Payment payment = savePayment(PaymentStatus.REJECTED);
        String reviewerToken = login("lifecycle_reviewer");

        mockMvc.perform(patch("/api/payments/{id}/approve", payment.getId())
                        .header("Authorization", "Bearer " + reviewerToken))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/payments/{id}/reject", payment.getId())
                        .header("Authorization", "Bearer " + reviewerToken))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidJwtCannotAccessProtectedPaymentApi() throws Exception {
        mockMvc.perform(get("/api/payments")
                        .header("Authorization", "Bearer definitely-not-a-valid-jwt"))
                .andExpect(status().isUnauthorized());
    }

    private Payment savePayment(PaymentStatus status) {
        Payment payment = new Payment();
        payment.setAmount(new BigDecimal("1250.00"));
        payment.setCurrency("INR");
        payment.setSender("Lifecycle Sender");
        payment.setReceiver("Lifecycle Receiver");
        payment.setIdempotencyKey("lifecycle-" + UUID.randomUUID());
        payment.setCreatedBy("lifecycle_customer");
        payment.setCreatedAt(LocalDateTime.now());
        payment.setStatus(status);
        return paymentRepository.saveAndFlush(payment);
    }

    private String login(String username) throws Exception {
        String body = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return body.replaceFirst(".*\\\"accessToken\\\":\\\"([^\\\"]+)\\\".*", "$1");
    }
}
