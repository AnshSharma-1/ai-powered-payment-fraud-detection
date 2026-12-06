package com.ansh.fraud_detection;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ansh.fraud_detection.security.AppUserRepository;
import com.ansh.fraud_detection.security.UserService;
import com.ansh.fraud_detection.entity.Payment;
import com.ansh.fraud_detection.entity.PaymentStatus;
import com.ansh.fraud_detection.repository.PaymentRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {
    private static final String PASSWORD = "StrongPass1!";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserService users;
    @Autowired private AppUserRepository userRepository;
    @Autowired private PaymentRepository paymentRepository;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        paymentRepository.deleteAll();
        users.registerUser("customer", PASSWORD, "CUSTOMER");
        users.registerUser("reviewer", PASSWORD, "REVIEWER");
    }

    @Test
    void protectedPaymentApiRejectsAnonymousRequests() throws Exception {
        mockMvc.perform(get("/api/payments"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginNormalizesUsernameAndReturnsJwt() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"CUSTOMER\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void customerCannotCreatePrivilegedUsersOrCallAiTestEndpoint() throws Exception {
        String token = login("customer");

        mockMvc.perform(post("/api/auth/admin/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newreviewer\",\"password\":\"" + PASSWORD + "\",\"role\":\"REVIEWER\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/ai/test")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotApproveAnotherPayment() throws Exception {
        Payment payment = new Payment();
        payment.setAmount(new BigDecimal("15.00"));
        payment.setCurrency("INR");
        payment.setSender("Alice");
        payment.setReceiver("Bob");
        payment.setIdempotencyKey("authorization-test-key");
        payment.setCreatedBy("customer");
        payment.setCreatedAt(LocalDateTime.now());
        payment.setStatus(PaymentStatus.PENDING);
        Payment saved = paymentRepository.saveAndFlush(payment);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/payments/{id}/approve", saved.getId())
                        .header("Authorization", "Bearer " + login("customer")))
                .andExpect(status().isForbidden());
    }


    @Test
    void customerCannotReadAnotherCustomersAuditHistory() throws Exception {
        Payment payment = savedPayment("someone-else");
        mockMvc.perform(get("/api/payments/{id}/audit", payment.getId())
                        .header("Authorization", "Bearer " + login("customer")))
                .andExpect(status().isForbidden());
    }

    @Test
    void reviewerCanReadAnotherCustomersAuditHistory() throws Exception {
        Payment payment = savedPayment("someone-else");
        mockMvc.perform(get("/api/payments/{id}/audit", payment.getId())
                        .header("Authorization", "Bearer " + login("reviewer")))
                .andExpect(status().isOk());
    }

    @Test
    void paymentRequestRejectsInvalidAmountBeforeCallingAi() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + login("customer"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":-5,\"currency\":\"INR\","
                                + "\"sender\":\"Alice\",\"receiver\":\"Bob\","
                                + "\"idempotencyKey\":\"invalid-amount\"}"))
                .andExpect(status().isBadRequest());
    }

    private Payment savedPayment(String owner) {
        Payment payment = new Payment();
        payment.setAmount(new BigDecimal("15.00"));
        payment.setCurrency("INR");
        payment.setSender("Alice");
        payment.setReceiver("Bob");
        payment.setIdempotencyKey("audit-" + owner + "-" + System.nanoTime());
        payment.setCreatedBy(owner);
        payment.setCreatedAt(LocalDateTime.now());
        payment.setStatus(PaymentStatus.PENDING);
        return paymentRepository.saveAndFlush(payment);
    }

    private String login(String username) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return body.replaceFirst(".*\\\"accessToken\\\":\\\"([^\\\"]+)\\\".*", "$1");
    }
}
