package com.fixforward.repairrequest.service;

import com.fixforward.repairrequest.entity.RepairRequest;
import com.fixforward.repairrequest.entity.RepairRequestStatus;
import com.fixforward.repairrequest.repository.RepairRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RepairRequestMatchingSnapshotServiceTest {
    @Mock private RepairRequestRepository repository;
    @InjectMocks private RepairRequestMatchingSnapshotService service;

    @Test
    void returnsNotFoundForUnknownRepairRequest() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> service.getSnapshot(id));

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void refusesRequestsThatHaveNotCompletedAssessment() {
        UUID id = UUID.randomUUID();
        RepairRequest request = baseRequest(RepairRequestStatus.PENDING);
        when(repository.findById(id)).thenReturn(Optional.of(request));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> service.getSnapshot(id));

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void refusesReadyRequestWhenMatchingFactsAreIncomplete() {
        UUID id = UUID.randomUUID();
        RepairRequest request = baseRequest(RepairRequestStatus.READY_FOR_MATCHING);
        when(repository.findById(id)).thenReturn(Optional.of(request));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> service.getSnapshot(id));

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void returnsCompleteAuthoritativeSnapshotIncludingCustomerOwner() {
        UUID id = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID assessmentId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        RepairRequest request = org.mockito.Mockito.mock(RepairRequest.class);

        when(repository.findById(id)).thenReturn(Optional.of(request));
        when(request.getId()).thenReturn(id);
        when(request.getCustomerId()).thenReturn(customerId);
        when(request.getStatus()).thenReturn(RepairRequestStatus.READY_FOR_MATCHING);
        when(request.getAssessmentId()).thenReturn(assessmentId);
        when(request.getProductId()).thenReturn(productId);
        when(request.getProductCategoryId()).thenReturn(categoryId);
        when(request.getFaultCategory()).thenReturn("DRAINAGE");
        when(request.getRequiredSkills()).thenReturn(List.of("drainage"));
        when(request.getServiceCity()).thenReturn("Hyderabad");
        when(request.getServiceState()).thenReturn("Telangana");
        when(request.getServicePostalCode()).thenReturn("500001");
        when(request.getServiceCountry()).thenReturn("IN");
        when(request.getRequestedAppointmentStart()).thenReturn(Instant.parse("2030-01-01T10:00:00Z"));
        when(request.getRequestedAppointmentEnd()).thenReturn(Instant.parse("2030-01-01T12:00:00Z"));

        var snapshot = service.getSnapshot(id);

        assertThat(snapshot.repairRequestId()).isEqualTo(id);
        assertThat(snapshot.customerId()).isEqualTo(customerId);
        assertThat(snapshot.status()).isEqualTo("READY_FOR_MATCHING");
        assertThat(snapshot.assessmentId()).isEqualTo(assessmentId);
        assertThat(snapshot.productId()).isEqualTo(productId);
        assertThat(snapshot.productCategoryId()).isEqualTo(categoryId);
        assertThat(snapshot.faultCategory()).isEqualTo("DRAINAGE");
        assertThat(snapshot.requiredSkills()).containsExactly("drainage");
        assertThat(snapshot.serviceLocation().city()).isEqualTo("Hyderabad");
        assertThat(snapshot.requestedAppointmentStart()).isEqualTo(Instant.parse("2030-01-01T10:00:00Z"));
        assertThat(snapshot.requestedAppointmentEnd()).isEqualTo(Instant.parse("2030-01-01T12:00:00Z"));
        assertThat(snapshot.snapshotVersion()).isEqualTo(2);
    }

    private RepairRequest baseRequest(RepairRequestStatus status) {
        RepairRequest request = org.mockito.Mockito.mock(RepairRequest.class);
        when(request.getStatus()).thenReturn(status);
        return request;
    }
}
