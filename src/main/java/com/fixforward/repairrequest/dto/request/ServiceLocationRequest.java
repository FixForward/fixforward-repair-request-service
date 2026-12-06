package com.fixforward.repairrequest.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ServiceLocationRequest(
        @NotBlank @Size(max = 100) String city,
        @NotBlank @Size(max = 100) String state,
        @Size(max = 20) String postalCode,
        @NotBlank @Size(min = 2, max = 2) String country) {
}
