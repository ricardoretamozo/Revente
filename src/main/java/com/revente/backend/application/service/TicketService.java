package com.revente.backend.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.revente.backend.application.dto.CreateTicketRequestDTO;
import com.revente.backend.infrastructure.exception.custom.EntityNotFoundException;
import com.revente.backend.infrastructure.persistence.entity.EventEntity;
import com.revente.backend.infrastructure.persistence.entity.TicketEntity;
import com.revente.backend.infrastructure.persistence.entity.UserEntity;
import com.revente.backend.infrastructure.persistence.repository.EventRepository;
import com.revente.backend.infrastructure.persistence.repository.TicketRepository;
import com.revente.backend.infrastructure.persistence.repository.UserRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TicketService {

        private final TicketRepository ticketRepository;
        private final EventRepository eventRepository;
        private final UserRepository userRepository;
        private final FileStorageService fileStorageService;

        @Transactional
        public TicketEntity createListing(String userId, CreateTicketRequestDTO request,
                        org.springframework.web.multipart.MultipartFile file) {
                // 1. Validate User
                UserEntity seller = userRepository.findById(UUID.fromString(userId))
                                .orElseThrow(() -> new EntityNotFoundException("Usuario vendedor no encontrado"));

                // 2. Validate Event
                EventEntity event = eventRepository.findById(request.getEventId())
                                .orElseThrow(() -> new EntityNotFoundException("Evento no encontrado"));
                if (event.getStatus() != EventEntity.EventStatus.ACTIVE) {
                        throw new IllegalArgumentException("El evento no está activo");
                }

                // 3. Store File
                String filePath = null;
                if (file != null && !file.isEmpty()) {
                        filePath = fileStorageService.store(file, "tickets");
                }

                // 4. Create Ticket
                TicketEntity ticket = new TicketEntity();
                ticket.setSeller(seller);
                ticket.setEvent(event);
                ticket.setSection(request.getSection());
                ticket.setRowSeat(request.getRowSeat());
                ticket.setOriginalPrice(request.getOriginalPrice());
                ticket.setListingPrice(request.getListingPrice());
                ticket.setQuantity(request.getQuantity());
                ticket.setStatus(TicketEntity.TicketStatus.AVAILABLE);
                ticket.setSecureStoragePath(filePath);

                return ticketRepository.save(ticket);
        }

        public org.springframework.data.domain.Page<TicketEntity> available(UUID eventId,
                        org.springframework.data.domain.Pageable pageable) {
                return ticketRepository.findByEvent_IdAndStatus(eventId, TicketEntity.TicketStatus.AVAILABLE, pageable);
        }

        public TicketEntity get(UUID id) {
                return ticketRepository.findById(id)
                                .orElseThrow(() -> new EntityNotFoundException("Ticket no encontrado"));
        }

        /** The seller's listings, newest first (withdrawn ones are hidden). */
        public java.util.List<TicketEntity> mine(String userId) {
                return ticketRepository.findBySeller_IdAndStatusNotOrderByCreatedAtDesc(UUID.fromString(userId),
                                TicketEntity.TicketStatus.WITHDRAWN);
        }

        @Transactional
        public TicketEntity update(String userId, UUID ticketId, com.revente.backend.application.dto.TicketUpdateRequest r) {
                TicketEntity ticket = ownEditable(userId, ticketId);
                if (r.listingPrice() != null) ticket.setListingPrice(r.listingPrice());
                if (r.quantity() != null) ticket.setQuantity(r.quantity());
                if (r.status() != null) {
                        if (r.status() != TicketEntity.TicketStatus.AVAILABLE
                                        && r.status() != TicketEntity.TicketStatus.PAUSED) {
                                throw new IllegalArgumentException("Solo puedes cambiar el estado a AVAILABLE o PAUSED");
                        }
                        ticket.setStatus(r.status());
                }
                return ticketRepository.save(ticket);
        }

        @Transactional
        public void withdraw(String userId, UUID ticketId) {
                TicketEntity ticket = ownEditable(userId, ticketId);
                ticket.setStatus(TicketEntity.TicketStatus.WITHDRAWN);
                ticketRepository.save(ticket);
        }

        /** Only the seller can edit, and only while the listing is not in a sale. */
        private TicketEntity ownEditable(String userId, UUID ticketId) {
                TicketEntity ticket = get(ticketId);
                if (!ticket.getSeller().getId().toString().equals(userId)) {
                        throw new com.revente.backend.infrastructure.exception.custom.ForbiddenException(
                                        "Solo el vendedor puede modificar esta publicación");
                }
                if (ticket.getStatus() != TicketEntity.TicketStatus.AVAILABLE
                                && ticket.getStatus() != TicketEntity.TicketStatus.PAUSED) {
                        throw new IllegalArgumentException("Esta publicación ya no se puede modificar");
                }
                return ticket;
        }
}
