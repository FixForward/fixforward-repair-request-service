package com.fixforward.repairrequest.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.fixforward.repairrequest.entity.FaultDetails;
import com.fixforward.repairrequest.entity.RepairRequest;
import com.fixforward.repairrequest.entity.RepairRequestStatus;
import com.fixforward.repairrequest.repository.RepairRequestRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ProviderRepairRequestDetailsSnapshotTest {
    private final RepairRequestRepository repository = mock(RepairRequestRepository.class);
    private final RepairRequestMatchingSnapshotService service =
            new RepairRequestMatchingSnapshotService(repository);

    @Test
    void returnsProviderSafeDetailsForReadyOrMatchedRequestWithoutCustomerIdentity() {
        UUID requestId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        UUID assessmentId = UUID.randomUUID();
        UUID attachmentId = UUID.randomUUID();
        RepairRequest request = mock(RepairRequest.class);
        FaultDetails fault = mock(FaultDetails.class);
        when(repository.findById(requestId)).thenReturn(Optional.of(request));
        when(request.getStatus()).thenReturn(RepairRequestStatus.READY_FOR_MATCHING);
        when(request.getId()).thenReturn(requestId);
        when(request.getProductId()).thenReturn(productId);
        when(request.getProductCategoryId()).thenReturn(categoryId);
        when(request.getAssessmentId()).thenReturn(assessmentId);
        when(request.getFaultCategory()).thenReturn("DRAIN_FAILURE");
        when(request.getRequiredSkills()).thenReturn(List.of("Plumbing", "Appliance Repair"));
        when(request.getServiceCity()).thenReturn("Hyderabad");
        when(request.getServiceState()).thenReturn("Telangana");
        when(request.getServicePostalCode()).thenReturn("500001");
        when(request.getServiceCountry()).thenReturn("IN");
        when(request.getFaultDetails()).thenReturn(fault);
        when(fault.getId()).thenReturn(UUID.randomUUID());
        when(fault.getFaultDescription()).thenReturn("Washer does not drain");
        when(fault.getErrorCode()).thenReturn("E21");
        when(fault.getAdditionalInformation()).thenReturn("Humming noise after cycle");
        when(request.getAttachmentDocumentIds()).thenReturn(List.of(attachmentId));
        when(request.getCreatedAt()).thenReturn(LocalDateTime.parse("2026-12-12T10:00:00"));
        when(request.getUpdatedAt()).thenReturn(LocalDateTime.parse("2026-12-12T10:00:00"));

        var response = service.getProviderDetails(requestId);

        assertThat(response.repairRequestId()).isEqualTo(requestId);
        assertThat(response.productId()).isEqualTo(productId);
        assertThat(response.productCategoryId()).isEqualTo(categoryId);
        assertThat(response.assessmentId()).isEqualTo(assessmentId);
        assertThat(response.faultDetails().faultDescription()).isEqualTo("Washer does not drain");
        assertThat(response.faultDetails().errorCode()).isEqualTo("E21");
        assertThat(response.attachmentDocumentIds()).containsExactly(attachmentId);
        assertThat(java.util.Arrays.stream(response.getClass().getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName))
                .doesNotContain("customerId");
    }

    @Test
    void rejectsRequestsThatAreNotReadyForMatchingOrMatched() {
        UUID requestId = UUID.randomUUID();
        RepairRequest request = mock(RepairRequest.class);
        when(repository.findById(requestId)).thenReturn(Optional.of(request));
        when(request.getStatus()).thenReturn(RepairRequestStatus.PENDING);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> service.getProviderDetails(requestId));

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }
}
