package com.fixforward.repairrequest.dto.request;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CreateRepairRequestRequestValidationTest {
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void rejectsMissingServiceLocation() {
        CreateRepairRequestRequest request = validRequest();
        request.setServiceLocation(null);

        assertTrue(validator.validate(request).stream()
                .anyMatch(error -> error.getPropertyPath().toString().equals("serviceLocation")));
    }

    @Test
    void acceptsCompleteServiceLocation() {
        assertFalse(validator.validate(validRequest()).stream()
                .anyMatch(error -> error.getPropertyPath().toString().startsWith("serviceLocation")));
    }

    private CreateRepairRequestRequest validRequest() {
        CreateRepairRequestRequest request = new CreateRepairRequestRequest();
        request.setProductId(java.util.UUID.randomUUID());
        CreateFaultDetailsRequest fault = new CreateFaultDetailsRequest();
        fault.setFaultDescription("Washing machine does not drain.");
        request.setFaultDetails(fault);
        request.setServiceLocation(new ServiceLocationRequest(
                "Hyderabad", "Telangana", "500001", "IN"));
        request.setRequestedAppointmentStart(Instant.parse("2030-01-01T10:00:00Z"));
        request.setRequestedAppointmentEnd(Instant.parse("2030-01-01T12:00:00Z"));
        return request;
    }
}
