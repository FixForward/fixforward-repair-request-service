package com.fixforward.repairrequest.service;

import com.fixforward.repairrequest.dto.response.MatchingSnapshotResponse;
import com.fixforward.repairrequest.dto.response.NotificationRecipientResponse;
import com.fixforward.repairrequest.dto.response.RepairRequestProductReferenceResponse;
import com.fixforward.repairrequest.dto.response.ProviderRepairRequestDetailsResponse;
import com.fixforward.repairrequest.entity.RepairRequest;
import com.fixforward.repairrequest.entity.RepairRequestStatus;
import com.fixforward.repairrequest.repository.RepairRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class RepairRequestMatchingSnapshotService {
    private final RepairRequestRepository repairRequestRepository;

    public RepairRequestMatchingSnapshotService(RepairRequestRepository repairRequestRepository) {
        this.repairRequestRepository = repairRequestRepository;
    }

    @Transactional(readOnly = true)
    public NotificationRecipientResponse getNotificationRecipient(UUID repairRequestId) {
        RepairRequest request = findRepairRequest(repairRequestId);
        return new NotificationRecipientResponse(request.getId(), request.getCustomerId());
    }

    @Transactional(readOnly = true)
    public RepairRequestProductReferenceResponse getProductReference(UUID repairRequestId) {
        RepairRequest request = findRepairRequest(repairRequestId);
        return new RepairRequestProductReferenceResponse(
                request.getId(), request.getCustomerId(), request.getProductId());
    }

    @Transactional(readOnly = true)
    public MatchingSnapshotResponse getSnapshot(UUID repairRequestId) {
        RepairRequest request = findRepairRequest(repairRequestId);
        if (request.getStatus() != RepairRequestStatus.READY_FOR_MATCHING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "REPAIR_REQUEST_NOT_READY_FOR_MATCHING");
        }
        if (request.getCustomerId() == null || request.getAssessmentId() == null
                || request.getProductCategoryId() == null || blank(request.getServiceCity())
                || blank(request.getServiceState()) || blank(request.getServiceCountry())
                || blank(request.getFaultCategory()) || request.getRequiredSkills() == null
                || request.getRequiredSkills().isEmpty()
                || request.getRequestedAppointmentStart() == null
                || request.getRequestedAppointmentEnd() == null
                || !request.getRequestedAppointmentEnd().isAfter(request.getRequestedAppointmentStart())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "MATCHING_SNAPSHOT_INCOMPLETE");
        }
        return new MatchingSnapshotResponse(
                request.getId(), request.getCustomerId(), request.getStatus().name(),
                request.getAssessmentId(), request.getProductId(), request.getProductCategoryId(),
                request.getFaultCategory(), List.copyOf(request.getRequiredSkills()),
                new MatchingSnapshotResponse.ServiceLocation(
                        request.getServiceCity(), request.getServiceState(),
                        request.getServicePostalCode(), request.getServiceCountry()),
                request.getRequestedAppointmentStart(), request.getRequestedAppointmentEnd(), 2);
    }

    @Transactional(readOnly = true)
    public ProviderRepairRequestDetailsResponse getProviderDetails(UUID repairRequestId) {
        RepairRequest request = findRepairRequest(repairRequestId);
        if (request.getStatus() != RepairRequestStatus.READY_FOR_MATCHING
                && request.getStatus() != RepairRequestStatus.MATCHED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "REPAIR_REQUEST_NOT_AVAILABLE_TO_MATCHING");
        }
        return ProviderRepairRequestDetailsResponse.from(request);
    }

    private RepairRequest findRepairRequest(UUID repairRequestId) {
        return repairRequestRepository.findById(repairRequestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "REPAIR_REQUEST_NOT_FOUND"));
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
