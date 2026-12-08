package com.repairloop.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;

/**
 * History of which technician handled a repair request. A request can be reassigned
 * (technician declines, customer rejects the quotation), so this is one-to-many;
 * repair_requests.assigned_technician_id points at the current ACTIVE one.
 */
@Entity
@Table(name = "technician_assignments")
public class TechnicianAssignment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_request_id")
    private RepairRequest repairRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "technician_id")
    private Technician technician;

    /** Who assigned the job: the customer, an admin, or null for automatic assignment. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by_id")
    private User assignedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AssignmentStatus status = AssignmentStatus.ACTIVE;

    /** Recommendation score of the technician when assigned (0-100). */
    @Column(name = "match_score")
    private Double matchScore;

    /** Technician-specific cost estimate shown to the customer when assigning. */
    @Column(name = "estimated_cost", precision = 12, scale = 2)
    private BigDecimal estimatedCost;

    @Column(length = 500)
    private String note;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    public RepairRequest getRepairRequest() { return repairRequest; }
    public void setRepairRequest(RepairRequest repairRequest) { this.repairRequest = repairRequest; }
    public Technician getTechnician() { return technician; }
    public void setTechnician(Technician technician) { this.technician = technician; }
    public User getAssignedBy() { return assignedBy; }
    public void setAssignedBy(User assignedBy) { this.assignedBy = assignedBy; }
    public AssignmentStatus getStatus() { return status; }
    public void setStatus(AssignmentStatus status) { this.status = status; }
    public Double getMatchScore() { return matchScore; }
    public void setMatchScore(Double matchScore) { this.matchScore = matchScore; }
    public BigDecimal getEstimatedCost() { return estimatedCost; }
    public void setEstimatedCost(BigDecimal estimatedCost) { this.estimatedCost = estimatedCost; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public LocalDateTime getEndedAt() { return endedAt; }
    public void setEndedAt(LocalDateTime endedAt) { this.endedAt = endedAt; }

    public void end(AssignmentStatus outcome, String reason) {
        this.status = outcome;
        this.endedAt = LocalDateTime.now();
        if (reason != null && !reason.isBlank()) {
            this.note = reason.length() > 500 ? reason.substring(0, 500) : reason;
        }
    }
}
