package com.revente.backend.application.service;

import com.revente.backend.infrastructure.persistence.entity.TransactionEntity;

/**
 * Payment provider with custody: the buyer's money stays with the provider until Revente
 * releases it to the seller or refunds it. Today a fake; later Mercado Pago (split payments).
 */
public interface PaymentGateway {

    /** Charges the buyer and holds the money. Returns the provider's payment reference. */
    String charge(TransactionEntity order);

    /** Pays the seller (total minus Revente's fee). */
    void release(TransactionEntity order);

    /** Gives the money back to the buyer. */
    void refund(TransactionEntity order);
}
