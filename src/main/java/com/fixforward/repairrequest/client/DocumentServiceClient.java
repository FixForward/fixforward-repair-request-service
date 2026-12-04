package com.fixforward.repairrequest.client;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DocumentServiceClient {

    private final RestClient restClient;

    public DocumentServiceClient(
            @Qualifier("documentServiceRestClient")
            RestClient restClient) {

        this.restClient = restClient;
    }

    public void verifyRepairRequestAttachments(
            List<UUID> documentIds,
            UUID authenticatedCustomerId,
            String accessToken) {

        if (documentIds == null || documentIds.isEmpty()) {
            return;
        }

        if (authenticatedCustomerId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated customer identity is missing"
            );
        }

        if (accessToken == null || accessToken.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication token is missing"
            );
        }

        // Validate the complete list before making any downstream calls.
        Set<UUID> uniqueDocumentIds = new HashSet<>();

        for (UUID documentId : documentIds) {

            if (documentId == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Attachment document ID must not be null"
                );
            }

            if (!uniqueDocumentIds.add(documentId)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Duplicate attachment document IDs are not allowed"
                );
            }
        }

        // Only after all IDs pass validation do we contact Document Service.
        for (UUID documentId : documentIds) {

            verifySingleDocument(
                    documentId,
                    authenticatedCustomerId,
                    accessToken
            );
        }
    }

    private void verifySingleDocument(
            UUID documentId,
            UUID authenticatedCustomerId,
            String accessToken) {

        try {

            DocumentMetadataResponse response =
                    restClient.get()
                            .uri(
                                    "/api/v1/documents/{documentId}",
                                    documentId
                            )
                            .headers(headers ->
                                    headers.setBearerAuth(accessToken))
                            .retrieve()

                            .onStatus(
                                    status ->
                                            status.value()
                                                    == HttpStatus.NOT_FOUND.value(),
                                    (request, responseEntity) -> {
                                        throw new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Document not found or not accessible"
                                        );
                                    }
                            )

                            .onStatus(
                                    HttpStatusCode::is4xxClientError,
                                    (request, responseEntity) -> {
                                        throw new ResponseStatusException(
                                                HttpStatus.BAD_GATEWAY,
                                                "Document Service rejected the verification request"
                                        );
                                    }
                            )

                            .onStatus(
                                    HttpStatusCode::is5xxServerError,
                                    (request, responseEntity) -> {
                                        throw new ResponseStatusException(
                                                HttpStatus.SERVICE_UNAVAILABLE,
                                                "Document Service is currently unavailable"
                                        );
                                    }
                            )

                            .body(DocumentMetadataResponse.class);

            validateDocumentResponse(
                    documentId,
                    authenticatedCustomerId,
                    response
            );

        } catch (ResourceAccessException exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to communicate with Document Service",
                    exception
            );

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unexpected response from Document Service",
                    exception
            );
        }
    }

    private void validateDocumentResponse(
            UUID requestedDocumentId,
            UUID authenticatedCustomerId,
            DocumentMetadataResponse response) {

        if (response == null
                || response.id() == null
                || response.ownerId() == null
                || response.documentType() == null
                || response.uploadStatus() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Document Service returned incomplete document metadata"
            );
        }

        if (!requestedDocumentId.equals(response.id())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Document Service returned an unexpected document ID"
            );
        }

        if (!authenticatedCustomerId.equals(response.ownerId())) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Document not found or not accessible"
            );
        }

        boolean supportedDocumentType =
                "REPAIR_PHOTO".equals(response.documentType())
                        || "REPAIR_VIDEO".equals(response.documentType());

        if (!supportedDocumentType) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only REPAIR_PHOTO and REPAIR_VIDEO documents "
                            + "can be attached to repair requests"
            );
        }

        if (!"COMPLETED".equals(response.uploadStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Attachment document upload is not completed"
            );
        }
    }
}