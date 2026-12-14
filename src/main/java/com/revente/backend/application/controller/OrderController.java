package com.revente.backend.application.controller;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.revente.backend.application.dto.OrderResponse;
import com.revente.backend.application.service.OrderService;
import com.revente.backend.common.ApiResponse;
import com.revente.backend.common.CurrentUser;

import lombok.RequiredArgsConstructor;

/**
 * Purchases. Flow: buy (or a matching offer) reserves the ticket for 15 minutes, pay holds
 * the money, the buyer downloads the ticket, and the money goes to the seller after the event.
 */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    /** Buy now at the listing price; the ticket is reserved until you pay. */
    @PostMapping("/buy/{ticketId}")
    public ResponseEntity<ApiResponse<OrderResponse>> buy(@PathVariable UUID ticketId) {
        return ok(orderService.buyNow(CurrentUser.id(), ticketId), "Entrada reservada, paga para completar");
    }

    /** Pays the order. Payments are simulated for now: always approved, no real money. */
    @PostMapping("/{id}/pay")
    public ResponseEntity<ApiResponse<OrderResponse>> pay(@PathVariable UUID id) {
        return ok(orderService.pay(CurrentUser.id(), id), "Pago recibido; el dinero queda en custodia hasta el evento");
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<OrderResponse>> get(@PathVariable UUID id) {
        return ok(orderService.getForUser(CurrentUser.id(), id), "Orden");
    }

    /** Ticket file, only for the buyer and only after paying. */
    @GetMapping("/{id}/ticket-file")
    public ResponseEntity<Resource> ticketFile(@PathVariable UUID id) {
        Path path = Path.of(orderService.ticketFile(CurrentUser.id(), id));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + path.getFileName() + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new FileSystemResource(path));
    }

    /** Buyer: the entry worked, pay the seller now. */
    @PostMapping("/{id}/confirm")
    public ResponseEntity<ApiResponse<OrderResponse>> confirm(@PathVariable UUID id) {
        return ok(orderService.confirm(CurrentUser.id(), id), "Gracias; el pago se liberó al vendedor");
    }

    /** Buyer: the entry did not work; the money stays frozen until an admin reviews it. */
    @PostMapping("/{id}/dispute")
    public ResponseEntity<ApiResponse<OrderResponse>> dispute(@PathVariable UUID id) {
        return ok(orderService.dispute(CurrentUser.id(), id), "Reclamo registrado; el pago queda congelado");
    }

    @GetMapping("/purchases")
    public ResponseEntity<ApiResponse<List<OrderResponse>>> purchases() {
        return ResponseEntity.ok(ApiResponse.success(
                orderService.purchases(CurrentUser.id()).stream().map(OrderResponse::from).toList(), "Mis compras"));
    }

    @GetMapping("/sales")
    public ResponseEntity<ApiResponse<List<OrderResponse>>> sales() {
        return ResponseEntity.ok(ApiResponse.success(
                orderService.sales(CurrentUser.id()).stream().map(OrderResponse::from).toList(), "Mis ventas"));
    }

    /** Admin: resolve a dispute in favor of the seller. */
    @PostMapping("/{id}/release")
    public ResponseEntity<ApiResponse<OrderResponse>> release(@PathVariable UUID id) {
        return ok(orderService.adminRelease(id), "Pago liberado al vendedor");
    }

    /** Admin: refund the buyer (fake or unusable ticket). */
    @PostMapping("/{id}/refund")
    public ResponseEntity<ApiResponse<OrderResponse>> refund(@PathVariable UUID id) {
        return ok(orderService.adminRefund(id), "Pago devuelto al comprador");
    }

    private static ResponseEntity<ApiResponse<OrderResponse>> ok(
            com.revente.backend.infrastructure.persistence.entity.TransactionEntity order, String message) {
        return ResponseEntity.ok(ApiResponse.success(OrderResponse.from(order), message));
    }
}
