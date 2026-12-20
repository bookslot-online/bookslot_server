package com.panasiuk.pidkati.service.stripe;

import com.panasiuk.pidkati.model.stripe.ProcessedStripeEvent;
import com.panasiuk.pidkati.repository.stripe.ProcessedStripeEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StripeEventIdempotencyServiceTest {

    @Mock private ProcessedStripeEventRepository repository;

    private StripeEventIdempotencyService service;

    @BeforeEach
    void setUp() {
        service = new StripeEventIdempotencyService(repository);
    }

    @Test
    void tryAcquire_returnsTrueAndPersistsOnFirstOccurrence() {
        when(repository.save(any(ProcessedStripeEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.tryAcquire("evt_1", "checkout.session.completed")).isTrue();

        ArgumentCaptor<ProcessedStripeEvent> captor = ArgumentCaptor.forClass(ProcessedStripeEvent.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo("evt_1");
        assertThat(captor.getValue().getType()).isEqualTo("checkout.session.completed");
    }

    @Test
    void tryAcquire_returnsFalseOnDuplicateEvent() {
        when(repository.save(any(ProcessedStripeEvent.class))).thenThrow(new DuplicateKeyException("dup"));

        assertThat(service.tryAcquire("evt_1", "checkout.session.completed")).isFalse();
    }

    @Test
    void tryAcquire_rejectsBlankEventId() {
        assertThat(service.tryAcquire(null, "checkout.session.completed")).isFalse();
        assertThat(service.tryAcquire("", "checkout.session.completed")).isFalse();
        assertThat(service.tryAcquire("   ", "checkout.session.completed")).isFalse();
    }
}
