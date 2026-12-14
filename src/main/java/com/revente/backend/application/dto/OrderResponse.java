package com.revente.backend.application.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import com.revente.backend.infrastructure.persistence.entity.TransactionEntity;

public record OrderResponse(
        UUID id,
        TicketResponse ticket,
        UUID buyerId,
        BigDecimal totalAmount,
        BigDecimal platformFee,
        BigDecimal sellerPayout,
        TransactionEntity.Status status,
        LocalDateTime reservedUntil,
        LocalDateTime paidAt,
        LocalDateTime releasedAt) {

    public static OrderResponse from(TransactionEntity o) {
        if (o == null) {
            return null;
        }
        return new OrderResponse(o.getId(), TicketResponse.from(o.getTicket()), o.getBuyer().getId(),
                o.getTotalAmount(), o.getPlatformFee(), o.getSellerPayout(), o.getStatus(), o.getReservedUntil(),
                o.getPaidAt(), o.getReleasedAt());
    }
}
