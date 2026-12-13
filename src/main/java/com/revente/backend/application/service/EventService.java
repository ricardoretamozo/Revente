package com.revente.backend.application.service;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.revente.backend.application.dto.EventRequest;
import com.revente.backend.infrastructure.exception.custom.EntityNotFoundException;
import com.revente.backend.infrastructure.persistence.entity.EventEntity;
import com.revente.backend.infrastructure.persistence.repository.EventRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EventService {

    private final EventRepository eventRepository;

    /** Active events, optionally filtered by category and a text in the title. */
    public Page<EventEntity> search(EventEntity.EventCategory category, String q, Pageable pageable) {
        String text = q == null ? "" : q.trim();
        return category == null
                ? eventRepository.findByStatusAndTitleContainingIgnoreCase(EventEntity.EventStatus.ACTIVE, text, pageable)
                : eventRepository.findByStatusAndCategoryAndTitleContainingIgnoreCase(
                        EventEntity.EventStatus.ACTIVE, category, text, pageable);
    }

    public EventEntity get(UUID id) {
        return eventRepository.findById(id).orElseThrow(() -> new EntityNotFoundException("Evento no encontrado"));
    }

    public EventEntity create(EventRequest r) {
        EventEntity e = new EventEntity();
        e.setStatus(EventEntity.EventStatus.ACTIVE);
        apply(e, r);
        return eventRepository.save(e);
    }

    public EventEntity update(UUID id, EventRequest r) {
        EventEntity e = get(id);
        apply(e, r);
        return eventRepository.save(e);
    }

    private static void apply(EventEntity e, EventRequest r) {
        if (r.title() != null) e.setTitle(r.title());
        if (r.description() != null) e.setDescription(r.description());
        if (r.location() != null) e.setLocation(r.location());
        if (r.eventDate() != null) e.setEventDate(r.eventDate());
        if (r.category() != null) e.setCategory(r.category());
        if (r.imageUrl() != null) e.setImageUrl(r.imageUrl());
        if (r.status() != null) e.setStatus(r.status());
    }
}
