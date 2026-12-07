package com.repairloop.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Repair lifecycle as a finite state machine. Only the transitions declared
 * here are allowed; every transition is written to the tracking table.
 */
public enum RepairStatus {
    SUBMITTED("Request Submitted", 1),
    DIAGNOSED("Device Diagnosed", 2),
    ESTIMATE_PROVIDED("Estimate Provided", 3),
    ESTIMATE_APPROVED("Estimate Approved", 4),
    IN_PROGRESS("Repair in Progress", 5),
    COMPLETED("Repair Completed", 6),
    CANCELLED("Cancelled", 0);

    private final String label;
    private final int step;

    RepairStatus(String label, int step) {
        this.label = label;
        this.step = step;
    }

    public String getLabel() { return label; }
    public int getStep() { return step; }

    public Set<RepairStatus> allowedNext() {
        return switch (this) {
            case SUBMITTED -> EnumSet.of(DIAGNOSED, CANCELLED);
            case DIAGNOSED -> EnumSet.of(ESTIMATE_PROVIDED, CANCELLED);
            case ESTIMATE_PROVIDED -> EnumSet.of(ESTIMATE_APPROVED, DIAGNOSED, CANCELLED);
            case ESTIMATE_APPROVED -> EnumSet.of(IN_PROGRESS, CANCELLED);
            case IN_PROGRESS -> EnumSet.of(COMPLETED);
            case COMPLETED, CANCELLED -> EnumSet.noneOf(RepairStatus.class);
        };
    }

    public boolean canTransitionTo(RepairStatus next) {
        return allowedNext().contains(next);
    }

    public boolean isOpenForEstimates() {
        return this == DIAGNOSED || this == ESTIMATE_PROVIDED;
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }
}
