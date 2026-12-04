package com.fixforward.repairrequest.entity;

public enum RepairRequestStatus {
    PENDING,
    RETRYING,
    READY_FOR_MATCHING,
    MATCHED,
    FAILED,
    CANCELLED;

    public boolean canTransitionTo(RepairRequestStatus nextStatus) {
        if (nextStatus == null) {
            return false;
        }

        return switch (this) {
            case PENDING -> nextStatus == RETRYING
                    || nextStatus == READY_FOR_MATCHING
                    || nextStatus == FAILED
                    || nextStatus == CANCELLED;
            case RETRYING -> nextStatus == PENDING
                    || nextStatus == READY_FOR_MATCHING
                    || nextStatus == FAILED
                    || nextStatus == CANCELLED;
            case READY_FOR_MATCHING -> nextStatus == MATCHED
                    || nextStatus == CANCELLED;
            case MATCHED, FAILED, CANCELLED -> false;
        };
    }
}