package com.revente.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.revente.backend.infrastructure.persistence.entity.EventEntity;
import com.revente.backend.infrastructure.persistence.entity.OfferEntity;
import com.revente.backend.infrastructure.persistence.entity.OfferEntity.OfferStatus;
import com.revente.backend.infrastructure.persistence.entity.TicketEntity;
import com.revente.backend.infrastructure.persistence.entity.TransactionEntity;
import com.revente.backend.infrastructure.persistence.entity.UserEntity;
import com.revente.backend.infrastructure.persistence.repository.OfferRepository;
import com.revente.backend.infrastructure.persistence.repository.TicketRepository;
import com.revente.backend.infrastructure.persistence.repository.TransactionRepository;
import com.revente.backend.infrastructure.persistence.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class OfferServiceTest {

    @Mock private OfferRepository offers;
    @Mock private TicketRepository tickets;
    @Mock private UserRepository users;
    @Mock private TransactionRepository orders;
    @Mock private OrderService orderService;

    private OfferService service;
    private final UserEntity bidder = new UserEntity();
    private final UserEntity seller = new UserEntity();
    private final TicketEntity ticket = new TicketEntity();

    @BeforeEach
    void setUp() {
        service = new OfferService(offers, tickets, users, orders, orderService, 48);
        bidder.setId(UUID.randomUUID());
        seller.setId(UUID.randomUUID());
        EventEntity event = new EventEntity();
        event.setEventDate(LocalDateTime.now().plusDays(10));
        ticket.setId(UUID.randomUUID());
        ticket.setEvent(event);
        ticket.setSeller(seller);
        ticket.setListingPrice(new BigDecimal("200"));
        ticket.setStatus(TicketEntity.TicketStatus.AVAILABLE);
        lenient().when(tickets.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        lenient().when(users.findById(bidder.getId())).thenReturn(Optional.of(bidder));
        lenient().when(offers.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void lowOffer_staysPending_untilEventOr48h() {
        OfferService.Result r = service.place(bidder.getId().toString(), ticket.getId(), new BigDecimal("150"));

        assertThat(r.offer().getStatus()).isEqualTo(OfferStatus.PENDING);
        assertThat(r.order()).isNull();
        verify(orderService, never()).reserve(any(), any(), any());
    }

    @Test
    void offerAtAskingPrice_closesTheSaleAtThatPrice() {
        TransactionEntity order = new TransactionEntity();
        when(orderService.reserve(bidder.getId().toString(), ticket, new BigDecimal("200"))).thenReturn(order);

        OfferService.Result r = service.place(bidder.getId().toString(), ticket.getId(), new BigDecimal("250"));

        assertThat(r.offer().getStatus()).isEqualTo(OfferStatus.ACCEPTED);
        assertThat(r.order()).isSameAs(order);
    }

    @Test
    void priceDrop_matchesBestPendingOffer() {
        OfferEntity best = new OfferEntity();
        best.setBidder(bidder);
        best.setAmountOffered(new BigDecimal("180"));
        best.setStatus(OfferStatus.PENDING);
        when(offers.findFirstByTicket_IdAndStatusOrderByAmountOfferedDescCreatedAtAsc(ticket.getId(),
                OfferStatus.PENDING)).thenReturn(Optional.of(best));

        ticket.setListingPrice(new BigDecimal("190"));
        assertThat(service.matchBestOffer(ticket)).isNull();

        ticket.setListingPrice(new BigDecimal("180"));
        service.matchBestOffer(ticket);
        assertThat(best.getStatus()).isEqualTo(OfferStatus.ACCEPTED);
        verify(orderService).reserve(eq(bidder.getId().toString()), eq(ticket), eq(new BigDecimal("180")));
    }
}
