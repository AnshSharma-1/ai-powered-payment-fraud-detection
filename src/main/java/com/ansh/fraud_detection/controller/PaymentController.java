package com.ansh.fraud_detection.controller;

import com.ansh.fraud_detection.dto.PaymentRequest;
import com.ansh.fraud_detection.dto.PaymentResponse;
import com.ansh.fraud_detection.entity.Payment;
import com.ansh.fraud_detection.entity.PaymentAudit;
import com.ansh.fraud_detection.service.PaymentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public PaymentResponse createPayment(@Valid @RequestBody PaymentRequest request) {
        // Map only client-approved fields. Ownership, status, timestamps and
        // fraud results are assigned by the backend.
        Payment payment = new Payment();
        payment.setAmount(request.amount());
        payment.setCurrency(request.currency());
        payment.setSender(request.sender());
        payment.setReceiver(request.receiver());
        payment.setIdempotencyKey(request.idempotencyKey());
        return paymentService.createPayment(payment);
    }

    @GetMapping
    public List<PaymentResponse> getAllPayments() {
        return paymentService.getAllPayments();
    }

    @PatchMapping("/{id}/approve")
    public PaymentResponse approvePayment(@PathVariable Long id) {
        return paymentService.approvePayment(id);
    }

    @PatchMapping("/{id}/reject")
    public PaymentResponse rejectPayment(@PathVariable Long id) {
        return paymentService.rejectPayment(id);
    }

    @GetMapping("/{id}/audit")
    public List<PaymentAudit> getPaymentAudit(@PathVariable Long id) {
        return paymentService.getPaymentAudit(id);
    }
}
