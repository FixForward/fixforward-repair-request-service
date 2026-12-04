package com.fixforward.repairrequest.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class DocumentServiceClientTest {

    private static final String BASE_URL =
            "http://localhost:8080";

    private static final UUID CUSTOMER_ID =
            UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    private static final String ACCESS_TOKEN =
            "identity-issued-access-token";

    private MockRestServiceServer mockServer;

    private DocumentServiceClient documentServiceClient;

    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(BASE_URL);

        mockServer = MockRestServiceServer
                .bindTo(builder)
                .build();

        documentServiceClient =
                new DocumentServiceClient(builder.build());
    }

    @AfterEach
    void verifyMockServer() {
        mockServer.verify();
    }

    @Test
    void forwardsOriginalBearerTokenAndAcceptsRepairPhoto() {

        UUID documentId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/v1/documents/" + documentId
                        )
                )
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(
                        "Authorization",
                        "Bearer " + ACCESS_TOKEN
                ))
                .andRespond(withSuccess(
                        documentResponse(
                                documentId,
                                CUSTOMER_ID,
                                "REPAIR_PHOTO",
                                "COMPLETED"
                        ),
                        MediaType.APPLICATION_JSON
                ));

        documentServiceClient.verifyRepairRequestAttachments(
                List.of(documentId),
                CUSTOMER_ID,
                ACCESS_TOKEN
        );
    }

    @Test
    void acceptsMultipleRepairAttachmentsIncludingRepairVideo() {

        UUID photoId = UUID.randomUUID();
        UUID videoId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/v1/documents/" + photoId
                        )
                )
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(
                        "Authorization",
                        "Bearer " + ACCESS_TOKEN
                ))
                .andRespond(withSuccess(
                        documentResponse(
                                photoId,
                                CUSTOMER_ID,
                                "REPAIR_PHOTO",
                                "COMPLETED"
                        ),
                        MediaType.APPLICATION_JSON
                ));

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/v1/documents/" + videoId
                        )
                )
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(
                        "Authorization",
                        "Bearer " + ACCESS_TOKEN
                ))
                .andRespond(withSuccess(
                        documentResponse(
                                videoId,
                                CUSTOMER_ID,
                                "REPAIR_VIDEO",
                                "COMPLETED"
                        ),
                        MediaType.APPLICATION_JSON
                ));

        documentServiceClient.verifyRepairRequestAttachments(
                List.of(photoId, videoId),
                CUSTOMER_ID,
                ACCESS_TOKEN
        );
    }

    @Test
    void mapsDocumentNotFoundToNotFound() {

        UUID documentId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/v1/documents/" + documentId
                        )
                )
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        ResponseStatusException exception = catchStatusException(
                () -> documentServiceClient.verifyRepairRequestAttachments(
                        List.of(documentId),
                        CUSTOMER_ID,
                        ACCESS_TOKEN
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void mapsOtherDocumentServiceClientErrorsToBadGateway() {

        UUID documentId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/v1/documents/" + documentId
                        )
                )
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        ResponseStatusException exception = catchStatusException(
                () -> documentServiceClient.verifyRepairRequestAttachments(
                        List.of(documentId),
                        CUSTOMER_ID,
                        ACCESS_TOKEN
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void mapsDocumentServiceServerErrorToServiceUnavailable() {

        UUID documentId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/v1/documents/" + documentId
                        )
                )
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        ResponseStatusException exception = catchStatusException(
                () -> documentServiceClient.verifyRepairRequestAttachments(
                        List.of(documentId),
                        CUSTOMER_ID,
                        ACCESS_TOKEN
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void rejectsDocumentResponseWithMismatchedDocumentId() {

        UUID requestedDocumentId = UUID.randomUUID();
        UUID returnedDocumentId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/v1/documents/"
                                        + requestedDocumentId
                        )
                )
                .andRespond(withSuccess(
                        documentResponse(
                                returnedDocumentId,
                                CUSTOMER_ID,
                                "REPAIR_PHOTO",
                                "COMPLETED"
                        ),
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = catchStatusException(
                () -> documentServiceClient.verifyRepairRequestAttachments(
                        List.of(requestedDocumentId),
                        CUSTOMER_ID,
                        ACCESS_TOKEN
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void rejectsDocumentOwnedByAnotherCustomer() {

        UUID documentId = UUID.randomUUID();
        UUID differentCustomerId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/v1/documents/" + documentId
                        )
                )
                .andRespond(withSuccess(
                        documentResponse(
                                documentId,
                                differentCustomerId,
                                "REPAIR_PHOTO",
                                "COMPLETED"
                        ),
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = catchStatusException(
                () -> documentServiceClient.verifyRepairRequestAttachments(
                        List.of(documentId),
                        CUSTOMER_ID,
                        ACCESS_TOKEN
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectsUnsupportedDocumentType() {

        UUID documentId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/v1/documents/" + documentId
                        )
                )
                .andRespond(withSuccess(
                        documentResponse(
                                documentId,
                                CUSTOMER_ID,
                                "INVOICE",
                                "COMPLETED"
                        ),
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = catchStatusException(
                () -> documentServiceClient.verifyRepairRequestAttachments(
                        List.of(documentId),
                        CUSTOMER_ID,
                        ACCESS_TOKEN
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsDocumentWhoseUploadIsNotCompleted() {

        UUID documentId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/v1/documents/" + documentId
                        )
                )
                .andRespond(withSuccess(
                        documentResponse(
                                documentId,
                                CUSTOMER_ID,
                                "REPAIR_PHOTO",
                                "PENDING"
                        ),
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = catchStatusException(
                () -> documentServiceClient.verifyRepairRequestAttachments(
                        List.of(documentId),
                        CUSTOMER_ID,
                        ACCESS_TOKEN
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void rejectsIncompleteDocumentMetadata() {

        UUID documentId = UUID.randomUUID();

        String incompleteResponse = """
                {
                    "id": "%s",
                    "ownerId": "%s",
                    "documentType": "REPAIR_PHOTO"
                }
                """.formatted(documentId, CUSTOMER_ID);

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/v1/documents/" + documentId
                        )
                )
                .andRespond(withSuccess(
                        incompleteResponse,
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = catchStatusException(
                () -> documentServiceClient.verifyRepairRequestAttachments(
                        List.of(documentId),
                        CUSTOMER_ID,
                        ACCESS_TOKEN
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void rejectsDuplicateDocumentIdsWithoutCallingDocumentService() {

        UUID documentId = UUID.randomUUID();

        ResponseStatusException exception = catchStatusException(
                () -> documentServiceClient.verifyRepairRequestAttachments(
                        List.of(documentId, documentId),
                        CUSTOMER_ID,
                        ACCESS_TOKEN
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsMissingAccessTokenWithoutCallingDocumentService() {

        UUID documentId = UUID.randomUUID();

        ResponseStatusException exception = catchStatusException(
                () -> documentServiceClient.verifyRepairRequestAttachments(
                        List.of(documentId),
                        CUSTOMER_ID,
                        null
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void acceptsNullOrEmptyAttachmentListWithoutCallingDocumentService() {

        documentServiceClient.verifyRepairRequestAttachments(
                null,
                CUSTOMER_ID,
                null
        );

        documentServiceClient.verifyRepairRequestAttachments(
                List.of(),
                CUSTOMER_ID,
                null
        );
    }

    private String documentResponse(
            UUID documentId,
            UUID ownerId,
            String documentType,
            String uploadStatus) {

        return """
                {
                    "id": "%s",
                    "ownerId": "%s",
                    "documentType": "%s",
                    "uploadStatus": "%s"
                }
                """.formatted(
                documentId,
                ownerId,
                documentType,
                uploadStatus
        );
    }

    private ResponseStatusException catchStatusException(
            Runnable operation) {

        try {
            operation.run();

        } catch (ResponseStatusException exception) {
            return exception;
        }

        throw new AssertionError(
                "Expected operation to throw ResponseStatusException"
        );
    }
}