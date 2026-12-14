package com.revente.backend.application.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import com.revente.backend.infrastructure.persistence.entity.OfferEntity;

/** An offer; {@code order} is set when the offer closed the sale (reserved, waiting for payment). */
public record OfferResponse(
        UUID id,
        UUID ticketId,
        String eventTitle,
        String bidderUsername,
        BigDecimal amountOffered,
        OfferEntity.OfferStatus status,
        LocalDateTime expiresAt,
        OrderResponse order) {

    public static OfferResponse from(OfferEntity o) {
        return from(o, null);
    }

    public static OfferResponse from(OfferEntity o, OrderResponse order) {
        return new OfferResponse(o.getId(), o.getTicket().getId(), o.getTicket().getEvent().getTitle(),
                o.getBidder().getUsername(), o.getAmountOffered(), o.getStatus(), o.getExpiresAt(), order);
    }
}
