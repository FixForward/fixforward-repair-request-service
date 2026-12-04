
package com.fixforward.repairrequest.controller;

import java.util.UUID;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.fixforward.repairrequest.dto.request.CreateRepairRequestRequest;
import com.fixforward.repairrequest.dto.response.RepairRequestResponse;
import com.fixforward.repairrequest.service.RepairRequestCreationService;
import com.fixforward.repairrequest.service.RepairRequestService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/repair-requests")
public class RepairRequestController {

    private final RepairRequestCreationService creationService;
    private final RepairRequestService repairRequestService;

    public RepairRequestController(
            RepairRequestCreationService creationService,
            RepairRequestService repairRequestService) {

        this.creationService = creationService;
        this.repairRequestService = repairRequestService;
    }

    @GetMapping
    public List<RepairRequestResponse> getCustomerRepairRequests(
            @AuthenticationPrincipal Jwt jwt) {
        return repairRequestService.getCustomerRepairRequests(
                extractCustomerId(jwt));
    }

    @GetMapping("/{repairRequestId}")
    public RepairRequestResponse getCustomerRepairRequest(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID repairRequestId) {
        return repairRequestService.getCustomerRepairRequest(
                extractCustomerId(jwt), repairRequestId);
    }

    @PostMapping
    public ResponseEntity<RepairRequestResponse> createRepairRequest(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateRepairRequestRequest request) {

        UUID customerId = extractCustomerId(jwt);

        String accessToken = jwt.getTokenValue();

        RepairRequestResponse response =
                creationService.createRepairRequest(
                        customerId,
                        accessToken,
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    private UUID extractCustomerId(Jwt jwt) {

        if (jwt == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated customer identity is missing"
            );
        }

        Object userIdClaim = jwt.getClaims().get("userId");

        if (!(userIdClaim instanceof String userId)
                || userId.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated token does not contain a valid customer identity"
            );
        }

        try {
            return UUID.fromString(userId);

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated token contains an invalid customer identity"
            );
        }
    }
}
