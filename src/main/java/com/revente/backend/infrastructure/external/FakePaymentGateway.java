package com.revente.backend.infrastructure.external;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.revente.backend.application.service.PaymentGateway;
import com.revente.backend.infrastructure.persistence.entity.TransactionEntity;

/** Simulated provider: every charge is approved and no real money moves. */
@Service
public class FakePaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(FakePaymentGateway.class);

    @Override
    public String charge(TransactionEntity order) {
        String ref = "fake_" + UUID.randomUUID();
        log.info("Fake payment: charged {} for order {} ({})", order.getTotalAmount(), order.getId(), ref);
        return ref;
    }

    @Override
    public void release(TransactionEntity order) {
        log.info("Fake payment: released {} to seller for order {}", order.getSellerPayout(), order.getId());
    }

    @Override
    public void refund(TransactionEntity order) {
        log.info("Fake payment: refunded {} to buyer for order {}", order.getTotalAmount(), order.getId());
    }
}
