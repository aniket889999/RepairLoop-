package com.repairloop.service;

import com.repairloop.domain.RepairStatus;

/** Domain events published inside the business transaction. */
public final class RepairEvents {

    private RepairEvents() {
    }

    public record StatusChanged(Long repairId, RepairStatus from, RepairStatus to, String note) {
    }

    public record RepairSubmitted(Long repairId) {
    }

    public record EstimateSubmitted(Long estimateId) {
    }
}
