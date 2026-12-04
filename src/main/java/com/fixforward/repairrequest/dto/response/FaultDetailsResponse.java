package com.fixforward.repairrequest.dto.response;

import java.util.UUID;

import com.fixforward.repairrequest.entity.FaultDetails;

public record FaultDetailsResponse(
        UUID id,
        String faultDescription,
        String errorCode,
        String additionalInformation
) {
    public static FaultDetailsResponse from(FaultDetails fault) {
        return new FaultDetailsResponse(
                fault.getId(),
                fault.getFaultDescription(),
                fault.getErrorCode(),
                fault.getAdditionalInformation()
        );
    }
}