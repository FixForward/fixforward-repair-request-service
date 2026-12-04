
package com.fixforward.repairrequest.client;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ProductServiceClient {

    private final RestClient restClient;

    public ProductServiceClient(
            @Qualifier("productServiceRestClient")
            RestClient restClient) {

        this.restClient = restClient;
    }

    public void verifyProductOwnership(
            UUID productId,
            String accessToken) {

        if (accessToken == null || accessToken.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication token is missing"
            );
        }

        try {

            ProductOwnershipResponse productResponse =
                    restClient.get()
                            .uri("/api/products/{productId}", productId)
                            .headers(headers ->
                                    headers.setBearerAuth(accessToken))
                            .retrieve()

                            .onStatus(
                                    status ->
                                            status.value() == HttpStatus.NOT_FOUND.value(),
                                    (request, response) -> {
                                        throw new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Product not found or not accessible"
                                        );
                                    }
                            )

                            .onStatus(
                                    HttpStatusCode::is4xxClientError,
                                    (request, response) -> {
                                        throw new ResponseStatusException(
                                                HttpStatus.BAD_GATEWAY,
                                                "Product Service rejected the ownership verification request"
                                        );
                                    }
                            )

                            .onStatus(
                                    HttpStatusCode::is5xxServerError,
                                    (request, response) -> {
                                        throw new ResponseStatusException(
                                                HttpStatus.SERVICE_UNAVAILABLE,
                                                "Product Service is currently unavailable"
                                        );
                                    }
                            )

                            .body(ProductOwnershipResponse.class);

            if (productResponse == null
                    || productResponse.id() == null
                    || !productId.equals(productResponse.id())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Product Service returned an invalid ownership response"
                );
            }

        } catch (ResourceAccessException exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to communicate with Product Service",
                    exception
            );

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unexpected response from Product Service",
                    exception
            );
        }
    }
}
