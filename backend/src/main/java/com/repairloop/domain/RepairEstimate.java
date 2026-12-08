package com.repairloop.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;

/**
 * A technician's quotation (final price after inspecting the device).
 * total = parts + labour + additional charges.
 */
@Entity
@Table(name = "repair_estimates",
        uniqueConstraints = @UniqueConstraint(name = "uk_estimate_request_tech", columnNames = {"repair_request_id", "technician_id"}))
public class RepairEstimate extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_request_id")
    private RepairRequest repairRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "technician_id")
    private Technician technician;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "part_id")
    private Part part;

    @Column(name = "labour_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal labourCost;

    @Column(name = "parts_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal partsCost;

    @Column(name = "additional_charges", nullable = false, precision = 12, scale = 2)
    private BigDecimal additionalCharges = BigDecimal.ZERO;

    @Column(name = "additional_charges_note", length = 300)
    private String additionalChargesNote;

    @Column(name = "total_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalCost;

    /** What the technician found when inspecting the device. */
    @Column(name = "inspection_findings", length = 1000)
    private String inspectionFindings;

    @Column(name = "estimated_days", nullable = false)
    private int estimatedDays;

    @Column(name = "warranty_days", nullable = false)
    private int warrantyDays;

    @Column(length = 1000)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstimateStatus status = EstimateStatus.PENDING;

    @Column(name = "valid_until", nullable = false)
    private LocalDateTime validUntil;

    public RepairRequest getRepairRequest() { return repairRequest; }
    public void setRepairRequest(RepairRequest repairRequest) { this.repairRequest = repairRequest; }
    public Technician getTechnician() { return technician; }
    public void setTechnician(Technician technician) { this.technician = technician; }
    public Part getPart() { return part; }
    public void setPart(Part part) { this.part = part; }
    public BigDecimal getLabourCost() { return labourCost; }
    public void setLabourCost(BigDecimal labourCost) { this.labourCost = labourCost; }
    public BigDecimal getPartsCost() { return partsCost; }
    public void setPartsCost(BigDecimal partsCost) { this.partsCost = partsCost; }
    public BigDecimal getAdditionalCharges() { return additionalCharges; }
    public void setAdditionalCharges(BigDecimal additionalCharges) { this.additionalCharges = additionalCharges; }
    public String getAdditionalChargesNote() { return additionalChargesNote; }
    public void setAdditionalChargesNote(String v) { this.additionalChargesNote = v; }
    public String getInspectionFindings() { return inspectionFindings; }
    public void setInspectionFindings(String inspectionFindings) { this.inspectionFindings = inspectionFindings; }
    public BigDecimal getTotalCost() { return totalCost; }
    public void setTotalCost(BigDecimal totalCost) { this.totalCost = totalCost; }
    public int getEstimatedDays() { return estimatedDays; }
    public void setEstimatedDays(int estimatedDays) { this.estimatedDays = estimatedDays; }
    public int getWarrantyDays() { return warrantyDays; }
    public void setWarrantyDays(int warrantyDays) { this.warrantyDays = warrantyDays; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public EstimateStatus getStatus() { return status; }
    public void setStatus(EstimateStatus status) { this.status = status; }
    public LocalDateTime getValidUntil() { return validUntil; }
    public void setValidUntil(LocalDateTime validUntil) { this.validUntil = validUntil; }
}
