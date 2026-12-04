package com.fixforward.repairrequest.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.fixforward.repairrequest.client.DocumentServiceClient;
import com.fixforward.repairrequest.client.ProductServiceClient;
import com.fixforward.repairrequest.dto.request.CreateRepairRequestRequest;
import com.fixforward.repairrequest.dto.response.RepairRequestResponse;

@Service
public class RepairRequestCreationService {

    private final ProductServiceClient productServiceClient;
    private final DocumentServiceClient documentServiceClient;
    private final RepairRequestService repairRequestService;

    public RepairRequestCreationService(
            ProductServiceClient productServiceClient,
            DocumentServiceClient documentServiceClient,
            RepairRequestService repairRequestService) {

        this.productServiceClient = productServiceClient;
        this.documentServiceClient = documentServiceClient;
        this.repairRequestService = repairRequestService;
    }

    public RepairRequestResponse createRepairRequest(
            UUID customerId,
            String accessToken,
            CreateRepairRequestRequest request) {

        // First verify product ownership.
        productServiceClient.verifyProductOwnership(
                request.getProductId(),
                accessToken
        );

        // Next verify all optional document attachments.
        // Document Service independently verifies ownership from userId.
        documentServiceClient.verifyRepairRequestAttachments(
                request.getAttachmentDocumentIds(),
                customerId,
                accessToken
        );

        // Start persistence only after all remote verification succeeds.
        return repairRequestService.createRepairRequest(
                customerId,
                request
        );
    }
}