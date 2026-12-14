package com.revente.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.revente.backend.infrastructure.exception.custom.ForbiddenException;
import com.revente.backend.infrastructure.persistence.entity.EventEntity;
import com.revente.backend.infrastructure.persistence.entity.TicketEntity;
import com.revente.backend.infrastructure.persistence.entity.TicketEntity.TicketStatus;
import com.revente.backend.infrastructure.persistence.entity.TransactionEntity;
import com.revente.backend.infrastructure.persistence.entity.TransactionEntity.Status;
import com.revente.backend.infrastructure.persistence.entity.UserEntity;
import com.revente.backend.infrastructure.persistence.repository.OfferRepository;
import com.revente.backend.infrastructure.persistence.repository.TicketRepository;
import com.revente.backend.infrastructure.persistence.repository.TransactionRepository;
import com.revente.backend.infrastructure.persistence.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private TransactionRepository orders;
    @Mock private TicketRepository tickets;
    @Mock private UserRepository users;
    @Mock private OfferRepository offers;
    @Mock private PaymentGateway payments;

    private OrderService service;
    private final UserEntity seller = user();
    private final UserEntity buyer = user();
    private TicketEntity ticket;

    @BeforeEach
    void setUp() {
        service = new OrderService(orders, tickets, users, offers, payments, new BigDecimal("10"), 15, 48);
        EventEntity event = new EventEntity();
        event.setStatus(EventEntity.EventStatus.ACTIVE);
        event.setEventDate(LocalDateTime.now().plusDays(10));
        ticket = new TicketEntity();
        ticket.setId(UUID.randomUUID());
        ticket.setEvent(event);
        ticket.setSeller(seller);
        ticket.setListingPrice(new BigDecimal("200.00"));
        ticket.setStatus(TicketStatus.AVAILABLE);
        lenient().when(users.findById(buyer.getId())).thenReturn(Optional.of(buyer));
        lenient().when(orders.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private static UserEntity user() {
        UserEntity u = new UserEntity();
        u.setId(UUID.randomUUID());
        return u;
    }

    private TransactionEntity reserved() {
        TransactionEntity o = service.reserve(buyer.getId().toString(), ticket, ticket.getListingPrice());
        o.setId(UUID.randomUUID());
        lenient().when(orders.findById(o.getId())).thenReturn(Optional.of(o));
        return o;
    }

    @Test
    void reserve_holdsTicket_andSplitsFee() {
        TransactionEntity order = reserved();

        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.PENDING_PAYMENT);
        assertThat(order.getStatus()).isEqualTo(Status.PENDING_PAYMENT);
        assertThat(order.getPlatformFee()).isEqualByComparingTo("20.00");
        assertThat(order.getSellerPayout()).isEqualByComparingTo("180.00");
        assertThat(order.getReservedUntil()).isAfter(LocalDateTime.now().plusMinutes(14));
    }

    @Test
    void cannotBuyOwnTicket_orUnavailableTicket() {
        assertThatThrownBy(() -> service.reserve(seller.getId().toString(), ticket, ticket.getListingPrice()))
                .isInstanceOf(IllegalArgumentException.class);
        ticket.setStatus(TicketStatus.SOLD);
        assertThatThrownBy(() -> service.reserve(buyer.getId().toString(), ticket, ticket.getListingPrice()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void pay_holdsMoney_andSellsTicket() {
        TransactionEntity order = reserved();
        when(payments.charge(order)).thenReturn("fake_1");

        service.pay(buyer.getId().toString(), order.getId());

        assertThat(order.getStatus()).isEqualTo(Status.PAID);
        assertThat(order.getPaymentGatewayRef()).isEqualTo("fake_1");
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.SOLD);
    }

    @Test
    void pay_afterReservationExpired_isRejected() {
        TransactionEntity order = reserved();
        order.setReservedUntil(LocalDateTime.now().minusMinutes(1));

        assertThatThrownBy(() -> service.pay(buyer.getId().toString(), order.getId()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void onlyBuyer_canPayOrDispute() {
        TransactionEntity order = reserved();
        assertThatThrownBy(() -> service.pay(seller.getId().toString(), order.getId()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void dispute_thenAdminRefund_returnsMoney() {
        TransactionEntity order = reserved();
        service.pay(buyer.getId().toString(), order.getId());

        service.dispute(buyer.getId().toString(), order.getId());
        assertThat(order.getStatus()).isEqualTo(Status.DISPUTED);
        assertThatThrownBy(() -> service.confirm(buyer.getId().toString(), order.getId()))
                .isInstanceOf(IllegalArgumentException.class);

        service.adminRefund(order.getId());
        verify(payments).refund(order);
        assertThat(order.getStatus()).isEqualTo(Status.REFUNDED);
    }

    @Test
    void expiredReservation_givesTicketBack() {
        TransactionEntity order = reserved();
        when(orders.findByStatusAndReservedUntilBefore(any(), any())).thenReturn(List.of(order));

        assertThat(service.expireReservations()).isEqualTo(1);
        assertThat(order.getStatus()).isEqualTo(Status.CANCELLED);
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.AVAILABLE);
    }

    @Test
    void paidOrders_areReleasedAfterTheEvent() {
        TransactionEntity order = reserved();
        service.pay(buyer.getId().toString(), order.getId());
        when(orders.findByStatusAndTicket_Event_EventDateBefore(any(), any())).thenReturn(List.of(order));

        service.releaseAfterEvents();

        verify(payments).release(order);
        assertThat(order.getStatus()).isEqualTo(Status.RELEASED);
        assertThat(order.getReleasedAt()).isNotNull();
    }
}
