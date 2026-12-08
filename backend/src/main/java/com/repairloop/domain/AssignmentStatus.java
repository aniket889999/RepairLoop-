package com.repairloop.domain;

/** Outcome of a technician assignment. Only one assignment per repair is ACTIVE at a time. */
public enum AssignmentStatus {
    ACTIVE, DECLINED, RELEASED, COMPLETED, CANCELLED
}
