package com.revente.backend.infrastructure.persistence.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.revente.backend.infrastructure.persistence.entity.TransactionEntity;
import com.revente.backend.infrastructure.persistence.entity.TransactionEntity.Status;

public interface TransactionRepository extends JpaRepository<TransactionEntity, UUID> {

    List<TransactionEntity> findByBuyer_IdOrderByCreatedAtDesc(UUID buyerId);

    List<TransactionEntity> findByTicket_Seller_IdAndStatusNotOrderByCreatedAtDesc(UUID sellerId, Status status);

    List<TransactionEntity> findByStatusAndReservedUntilBefore(Status status, LocalDateTime time);

    List<TransactionEntity> findByStatusAndTicket_Event_EventDateBefore(Status status, LocalDateTime time);

    Optional<TransactionEntity> findFirstByTicket_Event_IdAndStatusInOrderByPaidAtDesc(UUID eventId,
            List<Status> statuses);
}
