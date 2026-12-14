package com.revente.backend.infrastructure.persistence.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.revente.backend.infrastructure.persistence.entity.TicketEntity;

@Repository
public interface TicketRepository extends JpaRepository<TicketEntity, UUID> {

    Page<TicketEntity> findByEvent_IdAndStatus(UUID eventId, TicketEntity.TicketStatus status, Pageable pageable);

    java.util.Optional<TicketEntity> findFirstByEvent_IdAndStatusOrderByListingPriceAsc(UUID eventId,
            TicketEntity.TicketStatus status);

    List<TicketEntity> findBySeller_IdAndStatusNotOrderByCreatedAtDesc(UUID sellerId, TicketEntity.TicketStatus status);
}
