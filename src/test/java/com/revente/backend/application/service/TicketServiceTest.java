package com.revente.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import com.revente.backend.application.dto.CreateTicketRequestDTO;
import com.revente.backend.infrastructure.exception.custom.EntityNotFoundException;
import com.revente.backend.infrastructure.persistence.entity.EventEntity;
import com.revente.backend.infrastructure.persistence.entity.TicketEntity;
import com.revente.backend.infrastructure.persistence.entity.UserEntity;
import com.revente.backend.infrastructure.persistence.repository.EventRepository;
import com.revente.backend.infrastructure.persistence.repository.TicketRepository;
import com.revente.backend.infrastructure.persistence.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    @Mock private TicketRepository ticketRepository;
    @Mock private EventRepository eventRepository;
    @Mock private UserRepository userRepository;
    @Mock private FileStorageService fileStorageService;

    @InjectMocks private TicketService ticketService;

    private final UUID sellerId = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();
    private CreateTicketRequestDTO request;

    @BeforeEach
    void setUp() {
        request = CreateTicketRequestDTO.builder()
                .eventId(eventId)
                .section("Campo A")
                .rowSeat("F12")
                .originalPrice(new BigDecimal("250.00"))
                .listingPrice(new BigDecimal("230.00"))
                .quantity(2)
                .build();
    }

    @Test
    void createListing_withValidData_savesAvailableTicket() {
        UserEntity seller = new UserEntity();
        EventEntity event = new EventEntity();
        when(userRepository.findById(sellerId)).thenReturn(Optional.of(seller));
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        TicketEntity result = ticketService.createListing(sellerId.toString(), request, null);

        assertThat(result.getSeller()).isSameAs(seller);
        assertThat(result.getEvent()).isSameAs(event);
        assertThat(result.getStatus()).isEqualTo(TicketEntity.TicketStatus.AVAILABLE);
        assertThat(result.getListingPrice()).isEqualByComparingTo("230.00");
        assertThat(result.getQuantity()).isEqualTo(2);
        assertThat(result.getSecureStoragePath()).isNull();
        verify(fileStorageService, never()).store(any(), any());
    }

    @Test
    void createListing_withFile_storesFileAndKeepsPath() {
        MockMultipartFile file = new MockMultipartFile("file", "ticket.pdf", "application/pdf", new byte[] { 1, 2, 3 });
        when(userRepository.findById(sellerId)).thenReturn(Optional.of(new UserEntity()));
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(new EventEntity()));
        when(fileStorageService.store(file, "tickets")).thenReturn("tickets/abc.pdf");
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        TicketEntity result = ticketService.createListing(sellerId.toString(), request, file);

        assertThat(result.getSecureStoragePath()).isEqualTo("tickets/abc.pdf");
    }

    @Test
    void createListing_whenSellerMissing_throwsNotFound() {
        when(userRepository.findById(sellerId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ticketService.createListing(sellerId.toString(), request, null))
                .isInstanceOf(EntityNotFoundException.class);
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void createListing_whenEventMissing_throwsNotFound() {
        when(userRepository.findById(sellerId)).thenReturn(Optional.of(new UserEntity()));
        when(eventRepository.findById(eventId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ticketService.createListing(sellerId.toString(), request, null))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Evento");
        verify(ticketRepository, never()).save(any());
    }
}
