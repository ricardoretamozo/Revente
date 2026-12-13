package com.revente.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.revente.backend.infrastructure.persistence.entity.EventEntity;
import com.revente.backend.infrastructure.persistence.repository.EventRepository;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    @Mock private EventRepository eventRepository;
    @InjectMocks private EventService eventService;

    @Test
    void getActiveEvents_queriesActiveStatus() {
        List<EventEntity> events = List.of(new EventEntity(), new EventEntity());
        when(eventRepository.findActiveEvents("ACTIVE")).thenReturn(events);

        assertThat(eventService.getActiveEvents()).hasSize(2);
    }
}
