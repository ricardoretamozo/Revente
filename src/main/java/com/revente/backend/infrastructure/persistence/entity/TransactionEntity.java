package com.revente.backend.infrastructure.persistence.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A purchase (order). The money is held by the payment provider from PAID until it is
 * RELEASED to the seller (after the event, or when the buyer confirms) or REFUNDED.
 */
@Entity
@Table(name = "transactions")
@Getter
@Setter
@NoArgsConstructor
public class TransactionEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_id", nullable = false)
    private TicketEntity ticket;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id", nullable = false)
    private UserEntity buyer;

    /** What the buyer pays. */
    @Column(name = "total_amount", nullable = false)
    private BigDecimal totalAmount;

    /** Revente's commission, kept from the total. */
    @Column(name = "platform_fee", nullable = false)
    private BigDecimal platformFee;

    /** What the seller receives: total minus fee. */
    @Column(name = "seller_payout", nullable = false)
    private BigDecimal sellerPayout;

    @Column(name = "payment_gateway_ref")
    private String paymentGatewayRef;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    /** The ticket is held for this buyer until this time; unpaid orders are then cancelled. */
    @Column(name = "reserved_until", nullable = false)
    private LocalDateTime reservedUntil;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    public enum Status {
        PENDING_PAYMENT, PAID, DISPUTED, RELEASED, REFUNDED, CANCELLED
    }
}
