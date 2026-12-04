package com.fixforward.repairrequest.validation;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class UniqueUuidListValidator
        implements ConstraintValidator<UniqueUuidList, List<UUID>> {

    @Override
    public boolean isValid(
            List<UUID> values,
            ConstraintValidatorContext context) {

        if (values == null) {
            return true;
        }

        Set<UUID> uniqueValues = new HashSet<>();

        for (UUID value : values) {
            if (value == null || !uniqueValues.add(value)) {
                return false;
            }
        }

        return true;
    }
}
