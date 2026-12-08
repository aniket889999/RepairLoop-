package com.repairloop.service;

import com.repairloop.domain.RepairStatus;

/** Domain events published inside the business transaction; NotificationService turns them into notifications. */
public final class RepairEvents {

    private RepairEvents() {
    }

    public record StatusChanged(Long repairId, RepairStatus from, RepairStatus to, String note) {
    }

    public record TechnicianAssigned(Long repairId, Long technicianId) {
    }

    public record QuotationSubmitted(Long estimateId) {
    }

    /** A direct message to one user, for cases a status change alone does not cover. */
    public record Notice(Long userId, String title, String message, String link) {
    }
}
