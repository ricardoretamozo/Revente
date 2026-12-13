package com.revente.backend.application.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.revente.backend.infrastructure.persistence.entity.TicketEntity;
import com.revente.backend.infrastructure.persistence.entity.UserEntity;

/** Public view of a ticket: never exposes the seller's private data or the file path. */
public record TicketResponse(
        UUID id,
        UUID eventId,
        String eventTitle,
        String section,
        String rowSeat,
        BigDecimal originalPrice,
        BigDecimal listingPrice,
        Integer quantity,
        TicketEntity.TicketStatus status,
        boolean hasFile,
        Seller seller) {

    public record Seller(UUID id, String username, String fullName, BigDecimal avgRating, boolean verified) {
        static Seller from(UserEntity u) {
            return new Seller(u.getId(), u.getUsername(), u.getFullName(), u.getAvgRating(), u.isVerified());
        }
    }

    public static TicketResponse from(TicketEntity t) {
        return new TicketResponse(t.getId(), t.getEvent().getId(), t.getEvent().getTitle(), t.getSection(),
                t.getRowSeat(), t.getOriginalPrice(), t.getListingPrice(), t.getQuantity(), t.getStatus(),
                t.getSecureStoragePath() != null, Seller.from(t.getSeller()));
    }
}
