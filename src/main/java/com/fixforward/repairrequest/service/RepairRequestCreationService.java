
package com.fixforward.repairrequest.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.fixforward.repairrequest.client.ProductServiceClient;
import com.fixforward.repairrequest.dto.request.CreateRepairRequestRequest;
import com.fixforward.repairrequest.dto.response.RepairRequestResponse;

@Service
public class RepairRequestCreationService {

    private final ProductServiceClient productServiceClient;
    private final RepairRequestService repairRequestService;

    public RepairRequestCreationService(
            ProductServiceClient productServiceClient,
            RepairRequestService repairRequestService) {

        this.productServiceClient = productServiceClient;
        this.repairRequestService = repairRequestService;
    }

    public RepairRequestResponse createRepairRequest(
            UUID customerId,
            String accessToken,
            CreateRepairRequestRequest request) {

        // Verify that the authenticated customer owns the product.
        productServiceClient.verifyProductOwnership(
                request.getProductId(),
                accessToken
        );

        // Persist only after successful Product Service verification.
        return repairRequestService.createRepairRequest(
                customerId,
                request
        );
    }
}
