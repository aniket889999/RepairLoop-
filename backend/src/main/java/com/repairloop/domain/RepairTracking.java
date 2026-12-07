package com.repairloop.domain;

import jakarta.persistence.*;

/** Immutable audit entry for each lifecycle transition. */
@Entity
@Table(name = "repair_tracking")
public class RepairTracking extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_request_id")
    private RepairRequest repairRequest;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 30)
    private RepairStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 30)
    private RepairStatus toStatus;

    @Column(length = 500)
    private String note;

    /** Null when the change was made automatically by the system. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by_id")
    private User changedBy;

    public RepairRequest getRepairRequest() { return repairRequest; }
    public void setRepairRequest(RepairRequest repairRequest) { this.repairRequest = repairRequest; }
    public RepairStatus getFromStatus() { return fromStatus; }
    public void setFromStatus(RepairStatus fromStatus) { this.fromStatus = fromStatus; }
    public RepairStatus getToStatus() { return toStatus; }
    public void setToStatus(RepairStatus toStatus) { this.toStatus = toStatus; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public User getChangedBy() { return changedBy; }
    public void setChangedBy(User changedBy) { this.changedBy = changedBy; }
}
