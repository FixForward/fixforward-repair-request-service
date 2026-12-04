package com.fixforward.repairrequest.service;

import java.util.UUID;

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

    public RepairRequestService(
            RepairRequestRepository repairRequestRepository) {

        this.repairRequestRepository = repairRequestRepository;
    }

    @Transactional
    public RepairRequestResponse createRepairRequest(
            UUID customerId,
            CreateRepairRequestRequest request) {

        RepairRequest repairRequest = new RepairRequest(
                customerId,
                request.getProductId()
        );

        FaultDetails faultDetails = new FaultDetails(
                request.getFaultDetails().getFaultDescription(),
                request.getFaultDetails().getErrorCode(),
                request.getFaultDetails().getAdditionalInformation()
        );

        repairRequest.setFaultDetails(faultDetails);

        repairRequest.setAttachmentDocumentIds(
                request.getAttachmentDocumentIds()
        );

        RepairRequest savedRequest =
                repairRequestRepository.saveAndFlush(repairRequest);

        return RepairRequestResponse.from(savedRequest);
    }

    @Transactional
    public RepairRequestResponse updateStatus(
            UUID repairRequestId,
            RepairRequestStatus newStatus) {

        RepairRequest repairRequest = repairRequestRepository
                .findById(repairRequestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Repair request not found"
                ));

        repairRequest.transitionTo(newStatus);

        RepairRequest savedRequest =
                repairRequestRepository.saveAndFlush(repairRequest);

        return RepairRequestResponse.from(savedRequest);
    }
}
