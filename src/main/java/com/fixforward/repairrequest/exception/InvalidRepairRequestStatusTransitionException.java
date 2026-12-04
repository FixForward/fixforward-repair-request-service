package com.fixforward.repairrequest.exception;

import com.fixforward.repairrequest.entity.RepairRequestStatus;

public class InvalidRepairRequestStatusTransitionException
        extends RuntimeException {

    public InvalidRepairRequestStatusTransitionException(
            RepairRequestStatus currentStatus,
            RepairRequestStatus requestedStatus) {

        super("Repair request status cannot transition from "
                + currentStatus + " to " + requestedStatus);
    }
}