package com.fixforward.repairrequest.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fixforward.repairrequest.dto.request.CreateRepairRequestRequest;
import com.fixforward.repairrequest.dto.response.RepairRequestResponse;
import com.fixforward.repairrequest.entity.FaultDetails;
import com.fixforward.repairrequest.entity.RepairRequest;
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
            CreateRepairRequestRequest request) {

        RepairRequest repairRequest = new RepairRequest(
                request.getCustomerId(),
                request.getProductId()
        );

        FaultDetails faultDetails = new FaultDetails(
                request.getFaultDetails().getFaultDescription(),
                request.getFaultDetails().getErrorCode(),
                request.getFaultDetails().getAdditionalInformation()
        );

        repairRequest.setFaultDetails(faultDetails);

        RepairRequest savedRequest =
                repairRequestRepository.saveAndFlush(repairRequest);

        return RepairRequestResponse.from(savedRequest);
    }
}