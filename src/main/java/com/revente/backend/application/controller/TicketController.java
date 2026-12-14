package com.revente.backend.application.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.revente.backend.application.dto.CreateTicketRequestDTO;
import com.revente.backend.application.service.TicketService;
import com.revente.backend.common.ApiResponse;
import com.revente.backend.application.dto.TicketResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;
    private final com.revente.backend.application.service.OfferService offerService;

    @PostMapping(consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<TicketResponse>> createListing(
            @org.springframework.web.bind.annotation.RequestPart("data") @Valid CreateTicketRequestDTO request,
            @org.springframework.web.bind.annotation.RequestPart("file") org.springframework.web.multipart.MultipartFile file) {

        String userId = (String) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        TicketResponse createdTicket = TicketResponse.from(ticketService.createListing(userId, request, file));

        return ResponseEntity.ok(ApiResponse.success(createdTicket, "Ticket publicado correctamente"));
    }

    @PostMapping(consumes = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<TicketResponse>> createListingJson(
            @org.springframework.web.bind.annotation.RequestBody @Valid CreateTicketRequestDTO request) {

        String userId = (String) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        // Call service with null file
        TicketResponse createdTicket = TicketResponse.from(ticketService.createListing(userId, request, null));

        return ResponseEntity.ok(ApiResponse.success(createdTicket, "Ticket publicado correctamente (sin archivo)"));
    }

    @org.springframework.web.bind.annotation.GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TicketResponse>> getTicket(
            @org.springframework.web.bind.annotation.PathVariable java.util.UUID id) {
        return ResponseEntity.ok(ApiResponse.success(TicketResponse.from(ticketService.get(id)), "Ticket"));
    }

    /** My listings (all statuses except withdrawn). */
    @org.springframework.web.bind.annotation.GetMapping("/mine")
    public ResponseEntity<ApiResponse<java.util.List<TicketResponse>>> myTickets() {
        return ResponseEntity.ok(ApiResponse.success(
                ticketService.mine(com.revente.backend.common.CurrentUser.id()).stream().map(TicketResponse::from).toList(),
                "Mis publicaciones"));
    }

    /** Change price or quantity, or pause/resume (status PAUSED / AVAILABLE). */
    @org.springframework.web.bind.annotation.PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<TicketResponse>> updateTicket(
            @org.springframework.web.bind.annotation.PathVariable java.util.UUID id,
            @org.springframework.web.bind.annotation.RequestBody @Valid com.revente.backend.application.dto.TicketUpdateRequest request) {
        var ticket = ticketService.update(com.revente.backend.common.CurrentUser.id(), id, request);
        // A lower price may now meet the best offer: then the sale closes by itself
        var order = offerService.matchBestOffer(ticket);
        return ResponseEntity.ok(ApiResponse.success(TicketResponse.from(ticket),
                order != null ? "Publicación actualizada; una oferta coincidió y la entrada quedó reservada"
                        : "Publicación actualizada"));
    }

    /** Withdraw the listing (it disappears from the catalog). */
    @org.springframework.web.bind.annotation.DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> withdrawTicket(
            @org.springframework.web.bind.annotation.PathVariable java.util.UUID id) {
        ticketService.withdraw(com.revente.backend.common.CurrentUser.id(), id);
        return ResponseEntity.ok(ApiResponse.success(null, "Publicación retirada"));
    }
}
