package com.revente.backend.application.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.revente.backend.infrastructure.exception.custom.EntityNotFoundException;
import com.revente.backend.infrastructure.exception.custom.ForbiddenException;
import com.revente.backend.infrastructure.persistence.entity.EventEntity;
import com.revente.backend.infrastructure.persistence.entity.OfferEntity;
import com.revente.backend.infrastructure.persistence.entity.TicketEntity;
import com.revente.backend.infrastructure.persistence.entity.TicketEntity.TicketStatus;
import com.revente.backend.infrastructure.persistence.entity.TransactionEntity;
import com.revente.backend.infrastructure.persistence.entity.TransactionEntity.Status;
import com.revente.backend.infrastructure.persistence.repository.OfferRepository;
import com.revente.backend.infrastructure.persistence.repository.TicketRepository;
import com.revente.backend.infrastructure.persistence.repository.TransactionRepository;
import com.revente.backend.infrastructure.persistence.repository.UserRepository;

/**
 * Purchase flow: reserve the ticket, pay (money held by the provider), deliver the file,
 * then release the money to the seller after the event, or refund it on a dispute.
 */
@Service
public class OrderService {

    private final TransactionRepository orders;
    private final TicketRepository tickets;
    private final UserRepository users;
    private final OfferRepository offers;
    private final PaymentGateway payments;
    private final BigDecimal feePercent;
    private final int reservationMinutes;
    private final int releaseHoursAfterEvent;

    public OrderService(TransactionRepository orders, TicketRepository tickets, UserRepository users,
            OfferRepository offers, PaymentGateway payments,
            @Value("${app.marketplace.fee-percent:10}") BigDecimal feePercent,
            @Value("${app.marketplace.reservation-minutes:15}") int reservationMinutes,
            @Value("${app.marketplace.release-hours-after-event:48}") int releaseHoursAfterEvent) {
        this.orders = orders;
        this.tickets = tickets;
        this.users = users;
        this.offers = offers;
        this.payments = payments;
        this.feePercent = feePercent;
        this.reservationMinutes = reservationMinutes;
        this.releaseHoursAfterEvent = releaseHoursAfterEvent;
    }

    /** Buy now at the listing price. */
    @Transactional
    public TransactionEntity buyNow(String buyerId, UUID ticketId) {
        TicketEntity ticket = tickets.findById(ticketId)
                .orElseThrow(() -> new EntityNotFoundException("Ticket no encontrado"));
        return reserve(buyerId, ticket, ticket.getListingPrice());
    }

    /** Holds the ticket for the buyer at the given price until the reservation expires. */
    @Transactional
    public TransactionEntity reserve(String buyerId, TicketEntity ticket, BigDecimal price) {
        if (ticket.getStatus() != TicketStatus.AVAILABLE) {
            throw new IllegalArgumentException("Esta entrada ya no está disponible");
        }
        if (ticket.getSeller().getId().toString().equals(buyerId)) {
            throw new IllegalArgumentException("No puedes comprar tu propia entrada");
        }
        if (ticket.getEvent().getStatus() != EventEntity.EventStatus.ACTIVE) {
            throw new IllegalArgumentException("El evento no está activo");
        }
        BigDecimal fee = price.multiply(feePercent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        TransactionEntity order = new TransactionEntity();
        order.setTicket(ticket);
        order.setBuyer(users.findById(UUID.fromString(buyerId))
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado")));
        order.setTotalAmount(price);
        order.setPlatformFee(fee);
        order.setSellerPayout(price.subtract(fee));
        order.setStatus(Status.PENDING_PAYMENT);
        order.setReservedUntil(now().plusMinutes(reservationMinutes));

        // @Version on the ticket makes a second concurrent reservation fail instead of double selling
        ticket.setStatus(TicketStatus.PENDING_PAYMENT);
        tickets.saveAndFlush(ticket);
        return orders.save(order);
    }

    /** Charges the buyer; the provider holds the money and the ticket is sold. */
    @Transactional
    public TransactionEntity pay(String buyerId, UUID orderId) {
        TransactionEntity order = buyerOrder(buyerId, orderId);
        if (order.getStatus() != Status.PENDING_PAYMENT) {
            throw new IllegalArgumentException("Esta orden no está pendiente de pago");
        }
        if (order.getReservedUntil().isBefore(now())) {
            throw new IllegalArgumentException("La reserva venció. Vuelve a comprar la entrada.");
        }
        order.setPaymentGatewayRef(payments.charge(order));
        order.setStatus(Status.PAID);
        order.setPaidAt(now());
        order.getTicket().setStatus(TicketStatus.SOLD);
        // Nobody else can buy it now
        offers.findByTicket_IdAndStatusOrderByAmountOfferedDesc(order.getTicket().getId(),
                OfferEntity.OfferStatus.PENDING).forEach(o -> o.setStatus(OfferEntity.OfferStatus.REJECTED));
        return orders.save(order);
    }

    /** The entry worked: the buyer releases the money to the seller early. */
    @Transactional
    public TransactionEntity confirm(String buyerId, UUID orderId) {
        TransactionEntity order = buyerOrder(buyerId, orderId);
        requireStatus(order, Status.PAID);
        return release(order);
    }

    /** The entry did not work: the money stays frozen until an admin decides. */
    @Transactional
    public TransactionEntity dispute(String buyerId, UUID orderId) {
        TransactionEntity order = buyerOrder(buyerId, orderId);
        requireStatus(order, Status.PAID);
        order.setStatus(Status.DISPUTED);
        return orders.save(order);
    }

    /** Admin: the seller was right. */
    @Transactional
    public TransactionEntity adminRelease(UUID orderId) {
        TransactionEntity order = get(orderId);
        requireStatus(order, Status.PAID, Status.DISPUTED);
        return release(order);
    }

    /** Admin: the ticket was fake or unusable; refund the buyer and take the listing down. */
    @Transactional
    public TransactionEntity adminRefund(UUID orderId) {
        TransactionEntity order = get(orderId);
        requireStatus(order, Status.PAID, Status.DISPUTED);
        payments.refund(order);
        order.setStatus(Status.REFUNDED);
        order.getTicket().setStatus(TicketStatus.WITHDRAWN);
        return orders.save(order);
    }

    /** The ticket file is delivered only once the payment is held. */
    public String ticketFile(String buyerId, UUID orderId) {
        TransactionEntity order = buyerOrder(buyerId, orderId);
        requireStatus(order, Status.PAID, Status.DISPUTED, Status.RELEASED);
        String path = order.getTicket().getSecureStoragePath();
        if (path == null) {
            throw new EntityNotFoundException("El vendedor no subió un archivo; coordina la transferencia oficial");
        }
        return path;
    }

    public TransactionEntity getForUser(String userId, UUID orderId) {
        TransactionEntity order = get(orderId);
        boolean buyer = order.getBuyer().getId().toString().equals(userId);
        boolean seller = order.getTicket().getSeller().getId().toString().equals(userId);
        if (!buyer && !seller) {
            throw new ForbiddenException("Esta orden no es tuya");
        }
        return order;
    }

    public List<TransactionEntity> purchases(String userId) {
        return orders.findByBuyer_IdOrderByCreatedAtDesc(UUID.fromString(userId));
    }

    public List<TransactionEntity> sales(String userId) {
        return orders.findByTicket_Seller_IdAndStatusNotOrderByCreatedAtDesc(UUID.fromString(userId),
                Status.CANCELLED);
    }

    // ---- Scheduled jobs ----

    /** Unpaid reservations give the ticket back to the market. */
    @Transactional
    public int expireReservations() {
        List<TransactionEntity> expired = orders.findByStatusAndReservedUntilBefore(Status.PENDING_PAYMENT, now());
        expired.forEach(o -> {
            o.setStatus(Status.CANCELLED);
            o.getTicket().setStatus(TicketStatus.AVAILABLE);
        });
        return expired.size();
    }

    /** Paid orders without a dispute are released some hours after the event. */
    @Transactional
    public int releaseAfterEvents() {
        List<TransactionEntity> due = orders.findByStatusAndTicket_Event_EventDateBefore(Status.PAID,
                now().minusHours(releaseHoursAfterEvent));
        due.forEach(this::release);
        return due.size();
    }

    private TransactionEntity release(TransactionEntity order) {
        payments.release(order);
        order.setStatus(Status.RELEASED);
        order.setReleasedAt(now());
        return orders.save(order);
    }

    private TransactionEntity get(UUID orderId) {
        return orders.findById(orderId).orElseThrow(() -> new EntityNotFoundException("Orden no encontrada"));
    }

    private TransactionEntity buyerOrder(String buyerId, UUID orderId) {
        TransactionEntity order = get(orderId);
        if (!order.getBuyer().getId().toString().equals(buyerId)) {
            throw new ForbiddenException("Esta orden no es tuya");
        }
        return order;
    }

    private static void requireStatus(TransactionEntity order, Status... allowed) {
        for (Status s : allowed) {
            if (order.getStatus() == s) {
                return;
            }
        }
        throw new IllegalArgumentException("La orden está en estado " + order.getStatus());
    }

    private static LocalDateTime now() {
        return LocalDateTime.now();
    }
}
