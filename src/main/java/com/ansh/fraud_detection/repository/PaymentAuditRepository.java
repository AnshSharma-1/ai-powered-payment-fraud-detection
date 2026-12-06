package com.ansh.fraud_detection.repository;

import com.ansh.fraud_detection.entity.PaymentAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PaymentAuditRepository
        extends JpaRepository<PaymentAudit, Long> {
    List<PaymentAudit> findByPaymentIdOrderByChangedAtDesc(Long paymentId);
}