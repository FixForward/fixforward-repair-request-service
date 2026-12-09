package com.fixforward.repairrequest.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fixforward.repairrequest.client.DocumentServiceClient;
import com.fixforward.repairrequest.client.ProductOwnershipResponse;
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

    @Transactional
    public RepairRequestResponse createRepairRequest(
            UUID customerId, String accessToken, CreateRepairRequestRequest request) {
        ProductOwnershipResponse product = productServiceClient.verifyProductOwnership(
                request.getProductId(), accessToken);

        documentServiceClient.verifyRepairRequestAttachments(
                request.getAttachmentDocumentIds(), customerId, accessToken);

        RepairRequestResponse created = repairRequestService.createRepairRequest(
                customerId, request, product.categoryId());
        eventPublisher.publishSubmitted(created);
        return created;
    }
}
