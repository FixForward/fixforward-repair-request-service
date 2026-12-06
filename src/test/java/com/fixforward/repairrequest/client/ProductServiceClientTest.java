
package com.fixforward.repairrequest.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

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

class ProductServiceClientTest {

    private static final String BASE_URL =
            "http://localhost:8082";

    private MockRestServiceServer mockServer;

    private ProductServiceClient productServiceClient;

    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(BASE_URL);

        mockServer = MockRestServiceServer
                .bindTo(builder)
                .build();

        RestClient restClient = builder.build();

        productServiceClient =
                new ProductServiceClient(restClient);
    }

    @AfterEach
    void verifyMockServer() {
        mockServer.verify();
    }

    @Test
    void forwardsOriginalBearerTokenAndAcceptsOwnedProductResponse() {

        UUID productId = UUID.randomUUID();

        String originalAccessToken =
                "identity-issued-access-token";

        String responseBody = """
                {
                    "id": "%s",
                    "categoryId": "%s"
                }
                """.formatted(productId, UUID.randomUUID());

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/products/" + productId
                        )
                )
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(
                        "Authorization",
                        "Bearer " + originalAccessToken
                ))
                .andRespond(withSuccess(
                        responseBody,
                        MediaType.APPLICATION_JSON
                ));

        productServiceClient.verifyProductOwnership(
                productId,
                originalAccessToken
        );
    }

    @Test
    void mapsProductNotFoundToNotFound() {

        UUID productId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/products/" + productId
                        )
                )
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(
                        "Authorization",
                        "Bearer valid-access-token"
                ))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productServiceClient.verifyProductOwnership(
                        productId,
                        "valid-access-token"
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void mapsProductServiceServerErrorToServiceUnavailable() {

        UUID productId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/products/" + productId
                        )
                )
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(
                        HttpStatus.INTERNAL_SERVER_ERROR
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productServiceClient.verifyProductOwnership(
                        productId,
                        "valid-access-token"
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void mapsOtherProductServiceClientErrorsToBadGateway() {

        UUID productId = UUID.randomUUID();

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/products/" + productId
                        )
                )
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productServiceClient.verifyProductOwnership(
                        productId,
                        "valid-access-token"
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void rejectsProductServiceResponseWithMismatchedProductId() {

        UUID requestedProductId = UUID.randomUUID();
        UUID differentProductId = UUID.randomUUID();

        String responseBody = """
                {
                    "id": "%s"
                }
                """.formatted(differentProductId);

        mockServer.expect(
                        requestTo(
                                BASE_URL + "/api/products/"
                                        + requestedProductId
                        )
                )
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        responseBody,
                        MediaType.APPLICATION_JSON
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productServiceClient.verifyProductOwnership(
                        requestedProductId,
                        "valid-access-token"
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void rejectsMissingAccessTokenWithoutCallingProductService() {

        UUID productId = UUID.randomUUID();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productServiceClient.verifyProductOwnership(
                        productId,
                        null
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
