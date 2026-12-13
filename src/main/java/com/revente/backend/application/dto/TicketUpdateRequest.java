package com.revente.backend.application.dto;

import java.math.BigDecimal;

import com.revente.backend.infrastructure.persistence.entity.TicketEntity;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;

/** Seller edits a listing; null fields stay as they are. Status may be AVAILABLE or PAUSED. */
public record TicketUpdateRequest(
        @DecimalMin(value = "0.0", inclusive = false) BigDecimal listingPrice,
        @Min(1) Integer quantity,
        TicketEntity.TicketStatus status) {
}
