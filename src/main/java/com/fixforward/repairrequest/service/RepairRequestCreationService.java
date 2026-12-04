package com.fixforward.repairrequest.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.fixforward.repairrequest.client.DocumentServiceClient;
import com.fixforward.repairrequest.client.ProductServiceClient;
import com.fixforward.repairrequest.dto.request.CreateRepairRequestRequest;
import com.fixforward.repairrequest.dto.response.RepairRequestResponse;
import com.fixforward.repairrequest.event.RepairRequestEventPublisher;

@Service
public class RepairRequestCreationService {

    private final ProductServiceClient productServiceClient;
    private final DocumentServiceClient documentServiceClient;
    private final RepairRequestService repairRequestService;
    private final RepairRequestEventPublisher eventPublisher;

    public RepairRequestCreationService(
            ProductServiceClient productServiceClient,
            DocumentServiceClient documentServiceClient,
            RepairRequestService repairRequestService,
            RepairRequestEventPublisher eventPublisher) {

        this.productServiceClient = productServiceClient;
        this.documentServiceClient = documentServiceClient;
        this.repairRequestService = repairRequestService;
        this.eventPublisher = eventPublisher;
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
        RepairRequestResponse created = repairRequestService.createRepairRequest(
                customerId,
                request
        );
        // RepairRequestService commits its transaction before returning. Publish
        // only after persistence succeeds so consumers never receive an
        // identifier for a rolled-back request.
        eventPublisher.publishSubmitted(created);
        return created;
    }
}
