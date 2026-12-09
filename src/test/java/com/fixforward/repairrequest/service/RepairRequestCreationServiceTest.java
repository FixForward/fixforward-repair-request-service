package com.fixforward.repairrequest.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.fixforward.repairrequest.client.DocumentServiceClient;
import com.fixforward.repairrequest.client.ProductOwnershipResponse;
import com.fixforward.repairrequest.client.ProductServiceClient;
import com.fixforward.repairrequest.dto.request.CreateRepairRequestRequest;
import com.fixforward.repairrequest.dto.response.RepairRequestResponse;
import com.fixforward.repairrequest.event.RepairRequestEventPublisher;

class RepairRequestCreationServiceTest {
    private static final String ACCESS_TOKEN = "identity-issued-access-token";
    private final UUID customerId = UUID.randomUUID();
    private final UUID productId = UUID.randomUUID();
    private final UUID productCategoryId = UUID.randomUUID();
    private final UUID firstDocumentId = UUID.randomUUID();
    private final UUID secondDocumentId = UUID.randomUUID();

    @Mock private ProductServiceClient productServiceClient;
    @Mock private DocumentServiceClient documentServiceClient;
    @Mock private RepairRequestService repairRequestService;
    @Mock private RepairRequestEventPublisher eventPublisher;

    private RepairRequestCreationService creationService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        creationService = new RepairRequestCreationService(
                productServiceClient, documentServiceClient,
                repairRequestService, eventPublisher);
    }

    @Test
    void verifiesProductAndAttachmentsThenPersistsCategoryBeforePublishing() {
        CreateRepairRequestRequest request = validRequestWithAttachments();
        RepairRequestResponse created = org.mockito.Mockito.mock(RepairRequestResponse.class);
        when(repairRequestService.createRepairRequest(
                customerId, request, productCategoryId)).thenReturn(created);

        creationService.createRepairRequest(customerId, ACCESS_TOKEN, request);

        InOrder inOrder = inOrder(
                productServiceClient, documentServiceClient,
                repairRequestService, eventPublisher);
        inOrder.verify(productServiceClient).verifyProductOwnership(productId, ACCESS_TOKEN);
        inOrder.verify(documentServiceClient).verifyRepairRequestAttachments(
                List.of(firstDocumentId, secondDocumentId), customerId, ACCESS_TOKEN);
        inOrder.verify(repairRequestService).createRepairRequest(
                customerId, request, productCategoryId);
        inOrder.verify(eventPublisher).publishSubmitted(created);
    }

    @Test
    void doesNotPersistWhenDocumentVerificationFails() {
        CreateRepairRequestRequest request = validRequestWithAttachments();
        doThrow(new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Document not found or not accessible"))
                .when(documentServiceClient)
                .verifyRepairRequestAttachments(
                        List.of(firstDocumentId, secondDocumentId), customerId, ACCESS_TOKEN);

        assertThatThrownBy(() ->
                creationService.createRepairRequest(customerId, ACCESS_TOKEN, request))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(
                        ((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));

        verify(productServiceClient).verifyProductOwnership(productId, ACCESS_TOKEN);
        verify(repairRequestService, never())
                .createRepairRequest(customerId, request, productCategoryId);
        verify(eventPublisher, never()).publishSubmitted(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void doesNotVerifyAttachmentsOrPersistWhenProductVerificationFails() {
        CreateRepairRequestRequest request = validRequestWithAttachments();
        doThrow(new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Product not found or not accessible"))
                .when(productServiceClient).verifyProductOwnership(productId, ACCESS_TOKEN);

        assertThatThrownBy(() ->
                creationService.createRepairRequest(customerId, ACCESS_TOKEN, request))
                .isInstanceOf(ResponseStatusException.class);

        verify(productServiceClient).verifyProductOwnership(productId, ACCESS_TOKEN);
        verify(documentServiceClient, never()).verifyRepairRequestAttachments(
                List.of(firstDocumentId, secondDocumentId), customerId, ACCESS_TOKEN);
        verify(repairRequestService, never())
                .createRepairRequest(customerId, request, productCategoryId);
        verify(eventPublisher, never()).publishSubmitted(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void supportsRequestsWithoutDocumentAttachments() {
        CreateRepairRequestRequest request = validRequestWithAttachments();
        request.setAttachmentDocumentIds(null);

        creationService.createRepairRequest(customerId, ACCESS_TOKEN, request);

        verify(documentServiceClient).verifyRepairRequestAttachments(
                null, customerId, ACCESS_TOKEN);
        verify(repairRequestService).createRepairRequest(
                customerId, request, productCategoryId);
    }

    private CreateRepairRequestRequest validRequestWithAttachments() {
        CreateRepairRequestRequest request = new CreateRepairRequestRequest();
        request.setProductId(productId);
        request.setServiceLocation(new com.fixforward.repairrequest.dto.request.ServiceLocationRequest(
                "Hyderabad", "Telangana", "500001", "IN"));
        var faultDetails = new com.fixforward.repairrequest.dto.request.CreateFaultDetailsRequest();
        faultDetails.setFaultDescription("Washing machine does not drain.");
        request.setFaultDetails(faultDetails);
        request.setAttachmentDocumentIds(List.of(firstDocumentId, secondDocumentId));
        when(productServiceClient.verifyProductOwnership(productId, ACCESS_TOKEN))
                .thenReturn(new ProductOwnershipResponse(productId, productCategoryId));
        return request;
    }
}
