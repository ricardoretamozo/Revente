package com.revente.backend.infrastructure.persistence.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.revente.backend.infrastructure.persistence.entity.OfferEntity;
import com.revente.backend.infrastructure.persistence.entity.OfferEntity.OfferStatus;

public interface OfferRepository extends JpaRepository<OfferEntity, UUID> {

    List<OfferEntity> findByBidder_IdOrderByCreatedAtDesc(UUID bidderId);

    List<OfferEntity> findByTicket_IdAndStatusOrderByAmountOfferedDesc(UUID ticketId, OfferStatus status);

    Optional<OfferEntity> findFirstByTicket_IdAndStatusOrderByAmountOfferedDescCreatedAtAsc(UUID ticketId,
            OfferStatus status);

    List<OfferEntity> findByStatusAndExpiresAtBefore(OfferStatus status, LocalDateTime time);

    @Query("select max(o.amountOffered) from OfferEntity o where o.ticket.event.id = :eventId and o.status = 'PENDING'")
    java.math.BigDecimal highestBid(UUID eventId);
}
