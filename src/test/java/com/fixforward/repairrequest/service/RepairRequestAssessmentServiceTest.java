package com.fixforward.repairrequest.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.fixforward.repairrequest.entity.RepairRequest;
import com.fixforward.repairrequest.entity.RepairRequestStatus;
import com.fixforward.repairrequest.event.AIRepairAssessmentCompletedEvent;
import com.fixforward.repairrequest.event.AIRepairAssessmentFailedEvent;
import com.fixforward.repairrequest.repository.RepairRequestRepository;

class RepairRequestAssessmentServiceTest {

    @Mock
    private RepairRequestRepository repository;

    private RepairRequestAssessmentService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new RepairRequestAssessmentService(repository);
    }

    @Test
    void successfulAssessmentIsTheOnlyPathFromPendingToMatchable() {
        UUID id = UUID.randomUUID();
        RepairRequest request = request(id);
        when(repository.findById(id)).thenReturn(Optional.of(request));

        service.markAssessmentCompleted(new AIRepairAssessmentCompletedEvent(
                UUID.randomUUID(),
                AIRepairAssessmentCompletedEvent.EVENT_TYPE,
                AIRepairAssessmentCompletedEvent.SCHEMA_VERSION,
                Instant.now(),
                id,
                UUID.randomUUID()
        ));

        assertThat(request.getStatus())
                .isEqualTo(RepairRequestStatus.READY_FOR_MATCHING);
        verify(repository).saveAndFlush(request);
    }

    @Test
    void generalStatusTransitionCannotSkipAssessment() {
        RepairRequest pending = request(UUID.randomUUID());
        assertThatThrownBy(() -> pending.transitionTo(
                RepairRequestStatus.READY_FOR_MATCHING))
                .isInstanceOf(RuntimeException.class);

        RepairRequest retrying = request(UUID.randomUUID());
        retrying.transitionTo(RepairRequestStatus.RETRYING);
        assertThatThrownBy(() -> retrying.transitionTo(
                RepairRequestStatus.READY_FOR_MATCHING))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void retryableAndFinalFailuresKeepRequestOutOfMatching() {
        UUID retryId = UUID.randomUUID();
        RepairRequest retryingRequest = request(retryId);
        when(repository.findById(retryId)).thenReturn(Optional.of(retryingRequest));

        service.markAssessmentFailed(failedEvent(retryId, true, 1));

        assertThat(retryingRequest.getStatus())
                .isEqualTo(RepairRequestStatus.RETRYING);
        verify(repository).saveAndFlush(retryingRequest);

        UUID failedId = UUID.randomUUID();
        RepairRequest failedRequest = request(failedId);
        when(repository.findById(failedId)).thenReturn(Optional.of(failedRequest));

        service.markAssessmentFailed(failedEvent(failedId, false, 3));

        assertThat(failedRequest.getStatus()).isEqualTo(RepairRequestStatus.FAILED);
        verify(repository).saveAndFlush(failedRequest);
    }

    @Test
    void onlyReadyRequestsCanBeMarkedMatched() {
        RepairRequest pending = request(UUID.randomUUID());
        assertThatThrownBy(() -> pending.transitionTo(RepairRequestStatus.MATCHED))
                .isInstanceOf(RuntimeException.class);

        RepairRequest ready = request(UUID.randomUUID());
        ready.markAssessmentCompleted();
        ready.transitionTo(RepairRequestStatus.MATCHED);

        assertThat(ready.getStatus()).isEqualTo(RepairRequestStatus.MATCHED);
    }

    private RepairRequest request(UUID id) {
        return new RepairRequest(UUID.randomUUID(), UUID.randomUUID());
    }

    private AIRepairAssessmentFailedEvent failedEvent(
            UUID id,
            boolean retryable,
            int attempt) {
        return new AIRepairAssessmentFailedEvent(
                UUID.randomUUID(),
                AIRepairAssessmentFailedEvent.EVENT_TYPE,
                AIRepairAssessmentFailedEvent.SCHEMA_VERSION,
                Instant.now(),
                id,
                "ASSESSMENT_UNAVAILABLE",
                retryable,
                attempt
        );
    }
}
