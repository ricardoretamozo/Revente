package com.revente.backend.application.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.revente.backend.infrastructure.exception.custom.EntityNotFoundException;
import com.revente.backend.infrastructure.exception.custom.ForbiddenException;
import com.revente.backend.infrastructure.persistence.entity.OfferEntity;
import com.revente.backend.infrastructure.persistence.entity.OfferEntity.OfferStatus;
import com.revente.backend.infrastructure.persistence.entity.TicketEntity;
import com.revente.backend.infrastructure.persistence.entity.TransactionEntity;
import com.revente.backend.infrastructure.persistence.repository.OfferRepository;
import com.revente.backend.infrastructure.persistence.repository.TicketRepository;
import com.revente.backend.infrastructure.persistence.repository.TransactionRepository;
import com.revente.backend.infrastructure.persistence.repository.UserRepository;

/**
 * Bids on listings. When a bid reaches the asking price the sale closes by itself
 * (the ticket is reserved for the bidder), on either side: a high bid or a price drop.
 */
@Service
public class OfferService {

    /** An offer, plus the order it created when it matched. */
    public record Result(OfferEntity offer, TransactionEntity order) {}

    /** Price reference for an event. Any value can be null. */
    public record Market(BigDecimal lowestAsk, BigDecimal highestBid, BigDecimal lastSale) {}

    private final OfferRepository offers;
    private final TicketRepository tickets;
    private final UserRepository users;
    private final TransactionRepository orders;
    private final OrderService orderService;
    private final int offerHours;

    public OfferService(OfferRepository offers, TicketRepository tickets, UserRepository users,
            TransactionRepository orders, OrderService orderService,
            @Value("${app.marketplace.offer-hours:48}") int offerHours) {
        this.offers = offers;
        this.tickets = tickets;
        this.users = users;
        this.orders = orders;
        this.orderService = orderService;
        this.offerHours = offerHours;
    }

    @Transactional
    public Result place(String bidderId, UUID ticketId, BigDecimal amount) {
        TicketEntity ticket = tickets.findById(ticketId)
                .orElseThrow(() -> new EntityNotFoundException("Ticket no encontrado"));
        if (ticket.getStatus() != TicketEntity.TicketStatus.AVAILABLE) {
            throw new IllegalArgumentException("Esta entrada no recibe ofertas ahora");
        }
        if (ticket.getSeller().getId().toString().equals(bidderId)) {
            throw new IllegalArgumentException("No puedes ofertar por tu propia entrada");
        }
        OfferEntity offer = new OfferEntity();
        offer.setTicket(ticket);
        offer.setBidder(users.findById(UUID.fromString(bidderId))
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado")));
        offer.setAmountOffered(amount);
        LocalDateTime expires = LocalDateTime.now().plusHours(offerHours);
        offer.setExpiresAt(expires.isAfter(ticket.getEvent().getEventDate()) ? ticket.getEvent().getEventDate() : expires);

        // Bid meets the ask: the sale closes at the asking price
        if (amount.compareTo(ticket.getListingPrice()) >= 0) {
            offer.setStatus(OfferStatus.ACCEPTED);
            offers.save(offer);
            return new Result(offer, orderService.reserve(bidderId, ticket, ticket.getListingPrice()));
        }
        offer.setStatus(OfferStatus.PENDING);
        return new Result(offers.save(offer), null);
    }

    /** Seller accepts a lower offer: the ticket is reserved for the bidder at that amount. */
    @Transactional
    public Result accept(String sellerId, UUID offerId) {
        OfferEntity offer = pendingOfferForSeller(sellerId, offerId);
        offer.setStatus(OfferStatus.ACCEPTED);
        TransactionEntity order = orderService.reserve(offer.getBidder().getId().toString(), offer.getTicket(),
                offer.getAmountOffered());
        return new Result(offers.save(offer), order);
    }

    @Transactional
    public OfferEntity reject(String sellerId, UUID offerId) {
        OfferEntity offer = pendingOfferForSeller(sellerId, offerId);
        offer.setStatus(OfferStatus.REJECTED);
        return offers.save(offer);
    }

    @Transactional
    public OfferEntity cancel(String bidderId, UUID offerId) {
        OfferEntity offer = offers.findById(offerId)
                .orElseThrow(() -> new EntityNotFoundException("Oferta no encontrada"));
        if (!offer.getBidder().getId().toString().equals(bidderId)) {
            throw new ForbiddenException("Esta oferta no es tuya");
        }
        if (offer.getStatus() != OfferStatus.PENDING) {
            throw new IllegalArgumentException("La oferta ya no está pendiente");
        }
        offer.setStatus(OfferStatus.CANCELLED);
        return offers.save(offer);
    }

    /** After the seller lowers the price: if the best bid now reaches it, the sale closes. */
    @Transactional
    public TransactionEntity matchBestOffer(TicketEntity ticket) {
        if (ticket.getStatus() != TicketEntity.TicketStatus.AVAILABLE) {
            return null;
        }
        return offers.findFirstByTicket_IdAndStatusOrderByAmountOfferedDescCreatedAtAsc(ticket.getId(),
                OfferStatus.PENDING)
                .filter(best -> best.getAmountOffered().compareTo(ticket.getListingPrice()) >= 0)
                .map(best -> {
                    best.setStatus(OfferStatus.ACCEPTED);
                    return orderService.reserve(best.getBidder().getId().toString(), ticket,
                            ticket.getListingPrice());
                })
                .orElse(null);
    }

    public List<OfferEntity> mine(String bidderId) {
        return offers.findByBidder_IdOrderByCreatedAtDesc(UUID.fromString(bidderId));
    }

    /** Pending offers on one of my listings, best first. */
    public List<OfferEntity> received(String sellerId, UUID ticketId) {
        TicketEntity ticket = tickets.findById(ticketId)
                .orElseThrow(() -> new EntityNotFoundException("Ticket no encontrado"));
        if (!ticket.getSeller().getId().toString().equals(sellerId)) {
            throw new ForbiddenException("Solo el vendedor ve las ofertas de su entrada");
        }
        return offers.findByTicket_IdAndStatusOrderByAmountOfferedDesc(ticketId, OfferStatus.PENDING);
    }

    public Market market(UUID eventId) {
        BigDecimal lowestAsk = tickets.findFirstByEvent_IdAndStatusOrderByListingPriceAsc(eventId,
                TicketEntity.TicketStatus.AVAILABLE).map(TicketEntity::getListingPrice).orElse(null);
        BigDecimal lastSale = orders.findFirstByTicket_Event_IdAndStatusInOrderByPaidAtDesc(eventId,
                List.of(TransactionEntity.Status.PAID, TransactionEntity.Status.RELEASED))
                .map(TransactionEntity::getTotalAmount).orElse(null);
        return new Market(lowestAsk, offers.highestBid(eventId), lastSale);
    }

    @Transactional
    public int expireOffers() {
        List<OfferEntity> expired = offers.findByStatusAndExpiresAtBefore(OfferStatus.PENDING, LocalDateTime.now());
        expired.forEach(o -> o.setStatus(OfferStatus.EXPIRED));
        return expired.size();
    }

    private OfferEntity pendingOfferForSeller(String sellerId, UUID offerId) {
        OfferEntity offer = offers.findById(offerId)
                .orElseThrow(() -> new EntityNotFoundException("Oferta no encontrada"));
        if (!offer.getTicket().getSeller().getId().toString().equals(sellerId)) {
            throw new ForbiddenException("Solo el vendedor puede responder esta oferta");
        }
        if (offer.getStatus() != OfferStatus.PENDING) {
            throw new IllegalArgumentException("La oferta ya no está pendiente");
        }
        return offer;
    }
}
