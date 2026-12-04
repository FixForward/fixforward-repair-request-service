package com.fixforward.repairrequest.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fixforward.repairrequest.dto.request.CreateRepairRequestRequest;
import com.fixforward.repairrequest.dto.response.RepairRequestResponse;
import com.fixforward.repairrequest.service.RepairRequestService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/repair-requests")
public class RepairRequestController {

    private final RepairRequestService repairRequestService;

    public RepairRequestController(
            RepairRequestService repairRequestService) {
        this.repairRequestService = repairRequestService;
    }

    @PostMapping
    public ResponseEntity<RepairRequestResponse> createRepairRequest(
            @Valid @RequestBody CreateRepairRequestRequest request) {

        RepairRequestResponse response =
                repairRequestService.createRepairRequest(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}