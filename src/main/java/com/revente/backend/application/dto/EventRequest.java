package com.revente.backend.application.dto;

import java.time.LocalDateTime;

import com.revente.backend.infrastructure.persistence.entity.EventEntity;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Admin: create an event (all required) or update one (only non-null fields change). */
public record EventRequest(
        @NotBlank(groups = Create.class) String title,
        String description,
        @NotBlank(groups = Create.class) String location,
        @NotNull(groups = Create.class) @Future LocalDateTime eventDate,
        @NotNull(groups = Create.class) EventEntity.EventCategory category,
        String imageUrl,
        EventEntity.EventStatus status) {

    public interface Create {}
}
