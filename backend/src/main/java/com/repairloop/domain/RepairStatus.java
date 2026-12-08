package com.repairloop.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Repair lifecycle as a finite state machine with the six tracked stages.
 * Only the transitions declared here are allowed; every transition is written
 * to the repair_tracking (status history) table.
 *
 * <pre>
 * SUBMITTED -> TECHNICIAN_ASSIGNED -> INSPECTION -> QUOTATION_PROVIDED -> IN_PROGRESS -> COMPLETED
 *     ^               |                                  |
 *     +---- declined -+---------- quotation rejected ----+          (any open stage -> CANCELLED)
 * </pre>
 */
public enum RepairStatus {
    SUBMITTED("Request Submitted", 1),
    TECHNICIAN_ASSIGNED("Technician Assigned", 2),
    INSPECTION("Device Inspection", 3),
    QUOTATION_PROVIDED("Quotation Provided", 4),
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
            case SUBMITTED -> EnumSet.of(TECHNICIAN_ASSIGNED, CANCELLED);
            case TECHNICIAN_ASSIGNED -> EnumSet.of(INSPECTION, SUBMITTED, CANCELLED);
            case INSPECTION -> EnumSet.of(QUOTATION_PROVIDED, CANCELLED);
            case QUOTATION_PROVIDED -> EnumSet.of(IN_PROGRESS, SUBMITTED, CANCELLED);
            case IN_PROGRESS -> EnumSet.of(COMPLETED);
            case COMPLETED, CANCELLED -> EnumSet.noneOf(RepairStatus.class);
        };
    }

    public boolean canTransitionTo(RepairStatus next) {
        return allowedNext().contains(next);
    }

    /** Stages in which a technician holds the job (counts toward their workload). */
    public boolean isWithTechnician() {
        return this == TECHNICIAN_ASSIGNED || this == INSPECTION || this == QUOTATION_PROVIDED || this == IN_PROGRESS;
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }

    /** The six stages in display order (excludes CANCELLED). */
    public static RepairStatus[] stages() {
        return new RepairStatus[] {SUBMITTED, TECHNICIAN_ASSIGNED, INSPECTION, QUOTATION_PROVIDED, IN_PROGRESS,
                COMPLETED};
    }
}
