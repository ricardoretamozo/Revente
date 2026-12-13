package com.revente.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.revente.backend.application.dto.EventRequest;
import com.revente.backend.infrastructure.persistence.entity.EventEntity;
import com.revente.backend.infrastructure.persistence.repository.EventRepository;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    @Mock private EventRepository eventRepository;
    @InjectMocks private EventService eventService;

    private final PageRequest page = PageRequest.of(0, 20);

    @Test
    void search_withoutCategory_filtersOnlyByActiveAndText() {
        when(eventRepository.findByStatusAndTitleContainingIgnoreCase(EventEntity.EventStatus.ACTIVE, "rock", page))
                .thenReturn(new PageImpl<>(List.of(new EventEntity())));

        assertThat(eventService.search(null, " rock ", page).getContent()).hasSize(1);
    }

    @Test
    void search_withCategory_usesCategoryQuery() {
        eventService.search(EventEntity.EventCategory.SPORTS, null, page);

        verify(eventRepository).findByStatusAndCategoryAndTitleContainingIgnoreCase(
                EventEntity.EventStatus.ACTIVE, EventEntity.EventCategory.SPORTS, "", page);
    }

    @Test
    void create_startsActive() {
        when(eventRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> inv.getArgument(0));

        EventEntity e = eventService.create(new EventRequest("Show", null, "Lima",
                java.time.LocalDateTime.now().plusDays(3), EventEntity.EventCategory.CONCERT, null, null));

        assertThat(e.getStatus()).isEqualTo(EventEntity.EventStatus.ACTIVE);
        assertThat(e.getTitle()).isEqualTo("Show");
    }
}
