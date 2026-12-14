package com.revente.backend.application.controller;

import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.revente.backend.application.dto.EventRequest;
import com.revente.backend.application.dto.EventResponse;
import com.revente.backend.application.dto.TicketResponse;
import com.revente.backend.application.service.EventService;
import com.revente.backend.application.service.TicketService;
import com.revente.backend.common.ApiResponse;
import com.revente.backend.common.PageResponse;
import com.revente.backend.infrastructure.persistence.entity.EventEntity;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;
    private final TicketService ticketService;
    private final com.revente.backend.application.service.OfferService offerService;

    /** Active events by date, optionally filtered by category and title text. */
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<EventResponse>>> getEvents(
            @RequestParam(required = false) EventEntity.EventCategory category,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("eventDate"));
        return ResponseEntity.ok(ApiResponse.success(
                PageResponse.of(eventService.search(category, q, pageable), EventResponse::from), "Eventos activos"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EventResponse>> getEvent(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(EventResponse.from(eventService.get(id)), "Evento"));
    }

    /** Available tickets for an event, cheapest first. */
    @GetMapping("/{id}/tickets")
    public ResponseEntity<ApiResponse<PageResponse<TicketResponse>>> getEventTickets(@PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("listingPrice"));
        return ResponseEntity.ok(ApiResponse.success(
                PageResponse.of(ticketService.available(id, pageable), TicketResponse::from), "Tickets disponibles"));
    }

    /** Price reference: cheapest listing, best pending offer and last sale. */
    @GetMapping("/{id}/market")
    public ResponseEntity<ApiResponse<com.revente.backend.application.service.OfferService.Market>> market(
            @PathVariable UUID id) {
        eventService.get(id);
        return ResponseEntity.ok(ApiResponse.success(offerService.market(id), "Precios del evento"));
    }

    /** Admin only. */
    @PostMapping
    public ResponseEntity<ApiResponse<EventResponse>> createEvent(
            @Validated({ EventRequest.Create.class, jakarta.validation.groups.Default.class }) @RequestBody EventRequest request) {
        return ResponseEntity.ok(ApiResponse.success(EventResponse.from(eventService.create(request)), "Evento creado"));
    }

    /** Admin only. Send only the fields to change (e.g. status CANCELLED). */
    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<EventResponse>> updateEvent(@PathVariable UUID id,
            @Validated @RequestBody EventRequest request) {
        return ResponseEntity.ok(ApiResponse.success(EventResponse.from(eventService.update(id, request)),
                "Evento actualizado"));
    }
}
