package com.revente.backend.application.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.revente.backend.application.dto.OfferResponse;
import com.revente.backend.application.dto.OrderResponse;
import com.revente.backend.application.service.OfferService;
import com.revente.backend.common.ApiResponse;
import com.revente.backend.common.CurrentUser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class OfferController {

    public record PlaceOffer(@NotNull @DecimalMin(value = "0.0", inclusive = false) BigDecimal amount) {}

    private final OfferService offerService;

    /**
     * Make an offer. If it reaches the asking price the sale closes at that price: the
     * response carries the order, reserved for you until you pay.
     */
    @PostMapping("/api/v1/tickets/{ticketId}/offers")
    public ResponseEntity<ApiResponse<OfferResponse>> place(@PathVariable UUID ticketId,
            @Valid @RequestBody PlaceOffer request) {
        OfferService.Result r = offerService.place(CurrentUser.id(), ticketId, request.amount());
        return ResponseEntity.ok(ApiResponse.success(OfferResponse.from(r.offer(), OrderResponse.from(r.order())),
                r.order() != null ? "¡Coincidió con el precio! Entrada reservada, paga para completar"
                        : "Oferta enviada al vendedor"));
    }

    /** Seller: pending offers on my listing, best first. */
    @GetMapping("/api/v1/tickets/{ticketId}/offers")
    public ResponseEntity<ApiResponse<List<OfferResponse>>> received(@PathVariable UUID ticketId) {
        return ResponseEntity.ok(ApiResponse.success(
                offerService.received(CurrentUser.id(), ticketId).stream().map(OfferResponse::from).toList(),
                "Ofertas recibidas"));
    }

    @GetMapping("/api/v1/offers/mine")
    public ResponseEntity<ApiResponse<List<OfferResponse>>> mine() {
        return ResponseEntity.ok(ApiResponse.success(
                offerService.mine(CurrentUser.id()).stream().map(OfferResponse::from).toList(), "Mis ofertas"));
    }

    /** Seller accepts: the ticket is reserved for the bidder at the offered amount. */
    @PostMapping("/api/v1/offers/{id}/accept")
    public ResponseEntity<ApiResponse<OfferResponse>> accept(@PathVariable UUID id) {
        OfferService.Result r = offerService.accept(CurrentUser.id(), id);
        return ResponseEntity.ok(ApiResponse.success(OfferResponse.from(r.offer(), OrderResponse.from(r.order())),
                "Oferta aceptada; el comprador tiene la entrada reservada"));
    }

    @PostMapping("/api/v1/offers/{id}/reject")
    public ResponseEntity<ApiResponse<OfferResponse>> reject(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(
                OfferResponse.from(offerService.reject(CurrentUser.id(), id)), "Oferta rechazada"));
    }

    /** Bidder withdraws an offer that is still pending. */
    @PostMapping("/api/v1/offers/{id}/cancel")
    public ResponseEntity<ApiResponse<OfferResponse>> cancel(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(
                OfferResponse.from(offerService.cancel(CurrentUser.id(), id)), "Oferta cancelada"));
    }
}
