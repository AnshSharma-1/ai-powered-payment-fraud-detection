
package com.ansh.fraud_detection.service;

import com.ansh.fraud_detection.ai.FraudAiClient;
import com.ansh.fraud_detection.dto.PaymentResponse;
import com.ansh.fraud_detection.entity.Payment;
import com.ansh.fraud_detection.entity.PaymentStatus;
import com.ansh.fraud_detection.entity.PaymentAudit;
import com.ansh.fraud_detection.repository.PaymentRepository;
import com.ansh.fraud_detection.repository.PaymentAuditRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.NoSuchElementException;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final FraudAiClient fraudAiClient;
    private final PaymentAuditRepository paymentAuditRepository;
    private final TransactionTemplate transactionTemplate;

    public PaymentService(
            PaymentRepository paymentRepository,
            FraudAiClient fraudAiClient,
            PaymentAuditRepository paymentAuditRepository,
            TransactionTemplate transactionTemplate) {

        this.paymentRepository = paymentRepository;
        this.fraudAiClient = fraudAiClient;
        this.paymentAuditRepository = paymentAuditRepository;
        this.transactionTemplate = transactionTemplate;
    }

    private String getCurrentUsername() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new SecurityException("Authentication required");
        }

        return authentication.getName();
    }

    private boolean canViewAllPayments() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        return authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_REVIEWER")
                        || authority.getAuthority().equals("ROLE_ADMIN"));
    }

    public PaymentResponse createPayment(Payment payment) {

        String key = payment.getIdempotencyKey();

        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException(
                    "Idempotency key is required");
        }

        var existing = paymentRepository.findByIdempotencyKey(key);

        if (existing.isPresent()) {
            return toResponse(
                    validateAndReturn(existing.get(), payment));
        }

        try {
            Payment saved = transactionTemplate.execute(status -> savePayment(payment));
            if (saved == null) {
                throw new IllegalStateException("Payment transaction did not complete");
            }
            return toResponse(saved);

        } catch (DataIntegrityViolationException ex) {

            var saved = paymentRepository.findByIdempotencyKey(key);

            if (saved.isPresent()) {
                return toResponse(
                        validateAndReturn(saved.get(), payment));
            }

            throw ex;
        }
    }

    private Payment validateAndReturn(
            Payment oldPayment, Payment newPayment) {

        String username = getCurrentUsername();

        if (!Objects.equals(oldPayment.getCreatedBy(), username)) {
            throw new IllegalArgumentException(
                    "Idempotency key already belongs to another user");
        }

        if (oldPayment.getAmount().compareTo(newPayment.getAmount()) != 0
                || !Objects.equals(oldPayment.getCurrency(),
                                   newPayment.getCurrency())
                || !Objects.equals(oldPayment.getSender(),
                                   newPayment.getSender())
                || !Objects.equals(oldPayment.getReceiver(),
                                   newPayment.getReceiver())) {

            throw new IllegalArgumentException(
                    "Idempotency key already used for different payment details");
        }

        return oldPayment;
    }

    private PaymentResponse toResponse(Payment payment) {

        Double probability = payment.getFraudProbability();
        Integer prediction = payment.getFraudPrediction();

        String riskLevel;

        if (probability == null || prediction == null) {
            riskLevel = "UNKNOWN";
        } else if (probability < 0.30) {
            riskLevel = "LOW";
        } else if (probability < 0.70) {
            riskLevel = "MEDIUM";
        } else {
            riskLevel = "HIGH";
        }

        return new PaymentResponse(
                payment.getId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getSender(),
                payment.getReceiver(),
                payment.getStatus() == null
                        ? null : payment.getStatus().name(),
                payment.getCreatedAt(),
                payment.getIdempotencyKey(),
                prediction,
                probability,
                riskLevel
        );
    }

    private Payment savePayment(Payment payment) {

        String username = getCurrentUsername();

        payment.setCreatedBy(username);

        LocalDateTime now = LocalDateTime.now();
        payment.setCreatedAt(now);

        var prediction = fraudAiClient.predictFraud(
                payment.getAmount().doubleValue(),
                now.getHour(),
                1
        );

        int fraudPrediction =
                ((Number) prediction.get("fraudPrediction")).intValue();

        double fraudProbability =
                ((Number) prediction.get("fraudProbability")).doubleValue();

        payment.setFraudPrediction(fraudPrediction);
        payment.setFraudProbability(fraudProbability);

        if (fraudProbability >= 0.30) {
            payment.setStatus(PaymentStatus.UNDER_REVIEW);
        } else {
            payment.setStatus(PaymentStatus.PENDING);
        }

        Payment saved = paymentRepository.saveAndFlush(payment);
        paymentAuditRepository.save(new PaymentAudit(
                saved.getId(),
                null,
                saved.getStatus().name(),
                username
        ));
        return saved;
    }

    public List<PaymentResponse> getAllPayments() {

        String username = getCurrentUsername();

        List<Payment> payments = canViewAllPayments()
                ? paymentRepository.findAll()
                : paymentRepository.findByCreatedBy(username);

        return payments.stream()
                .map(this::toResponse)
                .toList();
    }

    @PreAuthorize("hasAnyRole('REVIEWER', 'ADMIN')")
    @Transactional
    public PaymentResponse approvePayment(Long id) {

        Payment payment = paymentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException(
                        "Payment not found with id: " + id));

        if (payment.getStatus() != PaymentStatus.PENDING
                && payment.getStatus() != PaymentStatus.UNDER_REVIEW) {

            throw new IllegalStateException(
                    "Only pending or under-review payments can be approved");
        }

        PaymentStatus oldStatus = payment.getStatus();

        payment.setStatus(PaymentStatus.APPROVED);

        Payment savedPayment = paymentRepository.save(payment);

        paymentAuditRepository.save(new PaymentAudit(
                savedPayment.getId(),
                oldStatus.name(),
                PaymentStatus.APPROVED.name(),
                getCurrentUsername()
        ));

        return toResponse(savedPayment);
    }

    @PreAuthorize("hasAnyRole('REVIEWER', 'ADMIN')")
    @Transactional
    public PaymentResponse rejectPayment(Long id) {

        Payment payment = paymentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException(
                        "Payment not found with id: " + id));

        if (payment.getStatus() != PaymentStatus.PENDING
                && payment.getStatus() != PaymentStatus.UNDER_REVIEW) {

            throw new IllegalStateException(
                    "Only pending or under-review payments can be rejected");
        }

        PaymentStatus oldStatus = payment.getStatus();

        payment.setStatus(PaymentStatus.REJECTED);

        Payment savedPayment = paymentRepository.save(payment);

        paymentAuditRepository.save(new PaymentAudit(
                savedPayment.getId(),
                oldStatus.name(),
                PaymentStatus.REJECTED.name(),
                getCurrentUsername()
        ));

        return toResponse(savedPayment);
    }

    public List<PaymentAudit> getPaymentAudit(Long paymentId) {

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new NoSuchElementException(
                        "Payment not found with id: " + paymentId));

        String username = getCurrentUsername();

        boolean isOwner = username.equals(payment.getCreatedBy());

        if (!isOwner && !canViewAllPayments()) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You are not authorized to view this payment's audit history");
        }

        return paymentAuditRepository
                .findByPaymentIdOrderByChangedAtDesc(paymentId);
    }
}
