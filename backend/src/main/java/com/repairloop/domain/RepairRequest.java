package com.repairloop.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.*;

@Entity
@Table(name = "repair_requests")
public class RepairRequest extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private User customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id")
    private Device device;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "repair_request_symptoms", joinColumns = @JoinColumn(name = "repair_request_id"))
    @Column(name = "symptom_code", length = 60)
    private Set<String> symptoms = new LinkedHashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RepairStatus status = RepairStatus.SUBMITTED;

    /** Top category from the rule-based diagnosis engine. */
    @Enumerated(EnumType.STRING)
    @Column(name = "primary_category", length = 30)
    private RepairCategory primaryCategory;

    @Column(name = "diagnosis_confidence")
    private Integer diagnosisConfidence;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_technician_id")
    private Technician assignedTechnician;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "accepted_estimate_id")
    private RepairEstimate acceptedEstimate;

    private Double latitude;
    private Double longitude;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "repair_request_images", joinColumns = @JoinColumn(name = "repair_request_id"))
    @OrderColumn(name = "position")
    @Column(name = "file_name", length = 120)
    private List<String> images = new ArrayList<>();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    // ----- platform cost estimate, calculated before the customer confirms -----

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "estimated_part_id")
    private Part estimatedPart;

    @Column(name = "estimated_parts_cost", precision = 12, scale = 2)
    private BigDecimal estimatedPartsCost;

    @Column(name = "estimated_labour_cost", precision = 12, scale = 2)
    private BigDecimal estimatedLabourCost;

    @Column(name = "estimated_additional_cost", precision = 12, scale = 2)
    private BigDecimal estimatedAdditionalCost;

    @Column(name = "estimated_total_cost", precision = 12, scale = 2)
    private BigDecimal estimatedTotalCost;

    public User getCustomer() { return customer; }
    public void setCustomer(User customer) { this.customer = customer; }
    public Device getDevice() { return device; }
    public void setDevice(Device device) { this.device = device; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Set<String> getSymptoms() { return symptoms; }
    public void setSymptoms(Set<String> symptoms) { this.symptoms = symptoms; }
    public RepairStatus getStatus() { return status; }
    public void setStatus(RepairStatus status) { this.status = status; }
    public RepairCategory getPrimaryCategory() { return primaryCategory; }
    public void setPrimaryCategory(RepairCategory primaryCategory) { this.primaryCategory = primaryCategory; }
    public Integer getDiagnosisConfidence() { return diagnosisConfidence; }
    public void setDiagnosisConfidence(Integer diagnosisConfidence) { this.diagnosisConfidence = diagnosisConfidence; }
    public Technician getAssignedTechnician() { return assignedTechnician; }
    public void setAssignedTechnician(Technician assignedTechnician) { this.assignedTechnician = assignedTechnician; }
    public RepairEstimate getAcceptedEstimate() { return acceptedEstimate; }
    public void setAcceptedEstimate(RepairEstimate acceptedEstimate) { this.acceptedEstimate = acceptedEstimate; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public List<String> getImages() { return images; }
    public void setImages(List<String> images) { this.images = images; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public Part getEstimatedPart() { return estimatedPart; }
    public void setEstimatedPart(Part estimatedPart) { this.estimatedPart = estimatedPart; }
    public BigDecimal getEstimatedPartsCost() { return estimatedPartsCost; }
    public void setEstimatedPartsCost(BigDecimal v) { this.estimatedPartsCost = v; }
    public BigDecimal getEstimatedLabourCost() { return estimatedLabourCost; }
    public void setEstimatedLabourCost(BigDecimal v) { this.estimatedLabourCost = v; }
    public BigDecimal getEstimatedAdditionalCost() { return estimatedAdditionalCost; }
    public void setEstimatedAdditionalCost(BigDecimal v) { this.estimatedAdditionalCost = v; }
    public BigDecimal getEstimatedTotalCost() { return estimatedTotalCost; }
    public void setEstimatedTotalCost(BigDecimal v) { this.estimatedTotalCost = v; }
}
