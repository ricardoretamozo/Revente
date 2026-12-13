package com.revente.backend.application.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import com.revente.backend.infrastructure.persistence.entity.EventEntity;

public record EventResponse(
        UUID id,
        String title,
        String description,
        String location,
        LocalDateTime eventDate,
        EventEntity.EventCategory category,
        String imageUrl,
        EventEntity.EventStatus status) {

    public static EventResponse from(EventEntity e) {
        return new EventResponse(e.getId(), e.getTitle(), e.getDescription(), e.getLocation(),
                e.getEventDate(), e.getCategory(), e.getImageUrl(), e.getStatus());
    }
}
