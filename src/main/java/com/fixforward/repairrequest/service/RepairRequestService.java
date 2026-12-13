package com.fixforward.repairrequest.service;

import java.util.UUID;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.fixforward.repairrequest.dto.request.CreateRepairRequestRequest;
import com.fixforward.repairrequest.dto.response.RepairRequestResponse;
import com.fixforward.repairrequest.entity.FaultDetails;
import com.fixforward.repairrequest.entity.RepairRequest;
import com.fixforward.repairrequest.entity.RepairRequestStatus;
import com.fixforward.repairrequest.repository.RepairRequestRepository;

@Service
public class RepairRequestService {
    private final RepairRequestRepository repairRequestRepository;

    public RepairRequestService(RepairRequestRepository repairRequestRepository) {
        this.repairRequestRepository = repairRequestRepository;
    }

    @Transactional
    public RepairRequestResponse createRepairRequest(
            UUID customerId, CreateRepairRequestRequest request) {
        return createRepairRequest(customerId, request, null);
    }

    @Transactional
    public RepairRequestResponse createRepairRequest(
            UUID customerId,
            CreateRepairRequestRequest request,
            UUID productCategoryId) {
        RepairRequest repairRequest = new RepairRequest(customerId, request.getProductId());
        repairRequest.setProductCategoryId(productCategoryId);
        repairRequest.setRequestedAppointmentWindow(
                request.getRequestedAppointmentStart(), request.getRequestedAppointmentEnd());

        var location = request.getServiceLocation();
        if (location == null) {
            throw new IllegalArgumentException("Service location is required for repair requests.");
        }
        repairRequest.setServiceLocation(
                location.city(), location.state(), location.postalCode(), location.country());

        FaultDetails faultDetails = new FaultDetails(
                request.getFaultDetails().getFaultDescription(),
                request.getFaultDetails().getErrorCode(),
                request.getFaultDetails().getAdditionalInformation());
        repairRequest.setFaultDetails(faultDetails);
        repairRequest.setAttachmentDocumentIds(request.getAttachmentDocumentIds());

        RepairRequest savedRequest = repairRequestRepository.saveAndFlush(repairRequest);
        return RepairRequestResponse.from(savedRequest);
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> getCustomerRepairRequests(UUID customerId) {
        return repairRequestRepository.findAllByCustomerIdOrderByCreatedAtDesc(customerId)
                .stream().map(RepairRequestResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public RepairRequestResponse getCustomerRepairRequest(
            UUID customerId, UUID repairRequestId) {
        RepairRequest repairRequest = repairRequestRepository
                .findByIdAndCustomerId(repairRequestId, customerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Repair request not found"));
        return RepairRequestResponse.from(repairRequest);
    }

    @Transactional
    public RepairRequestResponse updateStatus(
            UUID repairRequestId, RepairRequestStatus newStatus) {
        RepairRequest repairRequest = repairRequestRepository.findById(repairRequestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Repair request not found"));
        repairRequest.transitionTo(newStatus);
        return RepairRequestResponse.from(repairRequestRepository.saveAndFlush(repairRequest));
    }
}
