package com.fixforward.repairrequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.fixforward.repairrequest.client.DocumentServiceClient;
import com.fixforward.repairrequest.client.ProductOwnershipResponse;
import com.fixforward.repairrequest.client.ProductServiceClient;
import com.fixforward.repairrequest.event.RepairRequestEventPublisher;

@Testcontainers
@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=false")
@AutoConfigureMockMvc
class RepairRequestAttachmentIntegrationTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:16-alpine")
                    .withDatabaseName("repair_attachment_test_db")
                    .withUsername("repair_attachment_test_user")
                    .withPassword("test_only_password");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProductServiceClient productServiceClient;

    @MockitoBean
    private DocumentServiceClient documentServiceClient;

    @MockitoBean
    private RepairRequestEventPublisher eventPublisher;

    @DynamicPropertySource
    static void configurePostgreSql(DynamicPropertyRegistry registry) {

        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);

        registry.add(
                "fixforward.jwt.secret",
                () -> "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
        );
    }

    @BeforeEach
    void productServiceReturnsOwnedProductWithCategory() {
        when(productServiceClient.verifyProductOwnership(any(UUID.class), anyString()))
                .thenAnswer(invocation -> new ProductOwnershipResponse(
                        invocation.getArgument(0),
                        UUID.fromString("11111111-1111-4111-8111-111111111111")));
    }

    @Test
    void flywayV3CreatesAttachmentTableAndOnlyLocalForeignKey() {

        Integer successfulV3Migrations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history "
                        + "WHERE version = '3' AND success = TRUE",
                Integer.class
        );

        assertThat(successfulV3Migrations).isEqualTo(1);

        List<String> columns = jdbcTemplate.queryForList(
                "SELECT column_name "
                        + "FROM information_schema.columns "
                        + "WHERE table_schema = current_schema() "
                        + "AND table_name = 'repair_request_attachments' "
                        + "ORDER BY ordinal_position",
                String.class
        );

        assertThat(columns).containsExactly(
                "repair_request_id",
                "attachment_order",
                "document_id"
        );

        List<String> referencedTables = jdbcTemplate.queryForList(
                "SELECT confrelid::regclass::text "
                        + "FROM pg_constraint "
                        + "WHERE conrelid = "
                        + "'repair_request_attachments'::regclass "
                        + "AND contype = 'f'",
                String.class
        );

        assertThat(referencedTables).containsExactly("repair_requests");
    }

    @Test
    void createsRepairRequestAndPersistsMultipleAttachmentIdsInOrder()
            throws Exception {

        UUID customerId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        UUID firstDocumentId = UUID.randomUUID();
        UUID secondDocumentId = UUID.randomUUID();

        String requestBody = """
                {
                    "productId": "%s",
                    "requestedAppointmentStart": "2030-01-01T10:00:00Z",
                    "requestedAppointmentEnd": "2030-01-01T12:00:00Z",
                    "faultDetails": {
                        "faultDescription": "Washing machine is not draining",
                        "errorCode": null,
                        "additionalInformation": "Attachment persistence test"
                    },
                    "serviceLocation": {
                        "city": "Hyderabad",
                        "state": "Telangana",
                        "postalCode": "500001",
                        "country": "IN"
                    },
                    "attachmentDocumentIds": [
                        "%s",
                        "%s"
                    ]
                }
                """.formatted(
                productId,
                firstDocumentId,
                secondDocumentId
        );

        MvcResult result = mockMvc.perform(
                post("/api/v1/repair-requests")
                        .with(jwt()
                                .jwt(token -> token.claim(
                                        "userId",
                                        customerId.toString()
                                ))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_CUSTOMER")
                                ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody)
        )
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode response = objectMapper.readTree(
                result.getResponse().getContentAsString()
        );

        UUID repairRequestId =
                UUID.fromString(response.path("id").asString());

        assertThat(response.path("attachmentDocumentIds").size())
                .isEqualTo(2);

        assertThat(response.path("attachmentDocumentIds").get(0).asString())
                .isEqualTo(firstDocumentId.toString());

        assertThat(response.path("attachmentDocumentIds").get(1).asString())
                .isEqualTo(secondDocumentId.toString());

        List<UUID> persistedDocumentIds = jdbcTemplate.queryForList(
                "SELECT document_id "
                        + "FROM repair_request_attachments "
                        + "WHERE repair_request_id = ? "
                        + "ORDER BY attachment_order",
                UUID.class,
                repairRequestId
        );

        assertThat(persistedDocumentIds).containsExactly(
                firstDocumentId,
                secondDocumentId
        );

        List<Integer> persistedOrder = jdbcTemplate.queryForList(
                "SELECT attachment_order "
                        + "FROM repair_request_attachments "
                        + "WHERE repair_request_id = ? "
                        + "ORDER BY attachment_order",
                Integer.class,
                repairRequestId
        );

        assertThat(persistedOrder).containsExactly(0, 1);

        verify(productServiceClient)
                .verifyProductOwnership(eq(productId), anyString());

        verify(documentServiceClient)
                .verifyRepairRequestAttachments(
                        eq(List.of(firstDocumentId, secondDocumentId)),
                        eq(customerId),
                        anyString()
                );
    }

    @Test
    void createsRepairRequestWithoutAttachmentsForBackwardCompatibility()
            throws Exception {

        UUID customerId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        String requestBody = """
                {
                    "productId": "%s",
                    "requestedAppointmentStart": "2030-01-01T10:00:00Z",
                    "requestedAppointmentEnd": "2030-01-01T12:00:00Z",
                    "faultDetails": {
                        "faultDescription": "Refrigerator is not cooling",
                        "errorCode": null,
                        "additionalInformation": null
                    },
                    "serviceLocation": {
                        "city": "Hyderabad",
                        "state": "Telangana",
                        "postalCode": "500001",
                        "country": "IN"
                    }
                }
                """.formatted(productId);

        MvcResult result = mockMvc.perform(
                post("/api/v1/repair-requests")
                        .with(jwt()
                                .jwt(token -> token.claim(
                                        "userId",
                                        customerId.toString()
                                ))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_CUSTOMER")
                                ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody)
        )
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode response = objectMapper.readTree(
                result.getResponse().getContentAsString()
        );

        UUID repairRequestId =
                UUID.fromString(response.path("id").asString());

        assertThat(response.path("attachmentDocumentIds").isArray())
                .isTrue();

        assertThat(response.path("attachmentDocumentIds").isEmpty())
                .isTrue();

        Integer attachmentCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM repair_request_attachments "
                        + "WHERE repair_request_id = ?",
                Integer.class,
                repairRequestId
        );

        assertThat(attachmentCount).isZero();
    }

    @Test
    void doesNotPersistRepairRequestWhenDocumentVerificationFails()
            throws Exception {

        UUID customerId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();

        Integer requestsBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM repair_requests",
                Integer.class
        );

        Integer attachmentsBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM repair_request_attachments",
                Integer.class
        );

        doThrow(new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Document not found or not accessible"
        ))
                .when(documentServiceClient)
                .verifyRepairRequestAttachments(
                        eq(List.of(documentId)),
                        eq(customerId),
                        anyString()
                );

        String requestBody = """
                {
                    "productId": "%s",
                    "requestedAppointmentStart": "2030-01-01T10:00:00Z",
                    "requestedAppointmentEnd": "2030-01-01T12:00:00Z",
                    "faultDetails": {
                        "faultDescription": "Television display is blank",
                        "errorCode": null,
                        "additionalInformation": null
                    },
                    "serviceLocation": {
                        "city": "Hyderabad",
                        "state": "Telangana",
                        "postalCode": "500001",
                        "country": "IN"
                    },
                    "attachmentDocumentIds": [
                        "%s"
                    ]
                }
                """.formatted(productId, documentId);

        mockMvc.perform(
                post("/api/v1/repair-requests")
                        .with(jwt()
                                .jwt(token -> token.claim(
                                        "userId",
                                        customerId.toString()
                                ))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_CUSTOMER")
                                ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody)
        )
                .andExpect(status().isNotFound());

        verify(productServiceClient)
                .verifyProductOwnership(eq(productId), anyString());

        verify(documentServiceClient)
                .verifyRepairRequestAttachments(
                        eq(List.of(documentId)),
                        eq(customerId),
                        anyString()
                );

        Integer requestsAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM repair_requests",
                Integer.class
        );

        Integer attachmentsAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM repair_request_attachments",
                Integer.class
        );

        assertThat(requestsAfter).isEqualTo(requestsBefore);
        assertThat(attachmentsAfter).isEqualTo(attachmentsBefore);
    }

    @Test
    void historyEndpointsReturnOnlyRequestsOwnedByAuthenticatedCustomer()
            throws Exception {
        UUID customerId = UUID.randomUUID();
        UUID anotherCustomerId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        String requestBody = """
                {
                    "productId": "%s",
                    "requestedAppointmentStart": "2030-01-01T10:00:00Z",
                    "requestedAppointmentEnd": "2030-01-01T12:00:00Z",
                    "faultDetails": {
                        "faultDescription": "Dishwasher does not drain",
                        "errorCode": null,
                        "additionalInformation": "History API test"
                    },
                    "serviceLocation": {
                        "city": "Hyderabad",
                        "state": "Telangana",
                        "postalCode": "500001",
                        "country": "IN"
                    }
                }
                """.formatted(productId);

        MvcResult created = mockMvc.perform(
                post("/api/v1/repair-requests")
                        .with(jwt()
                                .jwt(token -> token.claim(
                                        "userId", customerId.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        UUID requestId = UUID.fromString(objectMapper.readTree(
                created.getResponse().getContentAsString()).path("id").asString());

        MvcResult history = mockMvc.perform(
                get("/api/v1/repair-requests")
                        .with(jwt()
                                .jwt(token -> token.claim(
                                        "userId", customerId.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode historyBody = objectMapper.readTree(
                history.getResponse().getContentAsString());
        assertThat(historyBody.isArray()).isTrue();
        List<String> historyIds = new java.util.ArrayList<>();
        historyBody.forEach(item -> historyIds.add(item.path("id").asString()));
        assertThat(historyIds).contains(requestId.toString());

        mockMvc.perform(
                get("/api/v1/repair-requests/{id}", requestId)
                        .with(jwt()
                                .jwt(token -> token.claim(
                                        "userId", customerId.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk());

        mockMvc.perform(
                get("/api/v1/repair-requests/{id}", requestId)
                        .with(jwt()
                                .jwt(token -> token.claim(
                                        "userId", anotherCustomerId.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void historyEndpointsRequireCustomerRole() throws Exception {
        mockMvc.perform(
                get("/api/v1/repair-requests")
                        .with(jwt()
                                .jwt(token -> token.claim(
                                        "userId", UUID.randomUUID().toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_PROVIDER"))))
                .andExpect(status().isForbidden());
    }
}
