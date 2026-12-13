package com.revente.backend.infrastructure.persistence.repository;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.revente.backend.infrastructure.persistence.entity.EventEntity;

@Repository
public interface EventRepository extends JpaRepository<EventEntity, UUID> {

    Page<EventEntity> findByStatusAndTitleContainingIgnoreCase(
            EventEntity.EventStatus status, String title, Pageable pageable);

    Page<EventEntity> findByStatusAndCategoryAndTitleContainingIgnoreCase(
            EventEntity.EventStatus status, EventEntity.EventCategory category, String title, Pageable pageable);
}
