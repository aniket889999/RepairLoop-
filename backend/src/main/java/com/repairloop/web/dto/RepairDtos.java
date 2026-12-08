package com.repairloop.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.EstimateStatus;
import com.repairloop.domain.RepairCategory;
import com.repairloop.domain.RepairStatus;
import com.repairloop.web.dto.CatalogDtos.DeviceDto;
import com.repairloop.web.dto.CatalogDtos.DiagnosisFindingDto;
import com.repairloop.web.dto.TechnicianDtos.ReviewDto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class RepairDtos {

    private RepairDtos() {
    }

    /**
     * @param partId     spare part the customer picked for the estimate (optional; cheapest compatible otherwise)
     * @param autoAssign assign the best-ranked available technician immediately
     */
    public record RepairCreate(@NotNull Long deviceId, @NotBlank @Size(max = 150) String title,
                               @NotBlank @Size(max = 2000) String description, Set<String> symptoms,
                               @DecimalMin("-90") @DecimalMax("90") Double latitude,
                               @DecimalMin("-180") @DecimalMax("180") Double longitude,
                               Long partId, Boolean autoAssign) {

        public RepairCreate(Long deviceId, String title, String description, Set<String> symptoms, Double latitude,
                            Double longitude) {
            this(deviceId, title, description, symptoms, latitude, longitude, null, false);
        }
    }

    /** Cost estimate before a request is confirmed. Give a device model or a registered device. */
    public record CostEstimateRequest(Long deviceModelId, Long deviceId, Set<String> symptoms,
                                      @Size(max = 2000) String description, RepairCategory repairCategory,
                                      Long partId, Long technicianId) {
    }

    public record CostLineDto(String code, String label, BigDecimal amount, String basis) {
    }

    public record CostEstimateDto(RepairCategory repairCategory, String repairLabel, Long partId, String partName,
                                  BigDecimal partsCost, BigDecimal labourCost, BigDecimal additionalCost,
                                  BigDecimal total, BigDecimal low, BigDecimal high, double labourHours,
                                  List<CostLineDto> lines, String rateSource) {
    }

    public record CostComparisonDto(BigDecimal estimated, BigDecimal quoted, BigDecimal difference,
                                    double differencePct, String verdict, String explanation,
                                    List<CostLineComparison> lines) {
    }

    public record CostLineComparison(String label, BigDecimal estimated, BigDecimal quoted) {
    }

    public record RepairSummaryDto(Long id, String title, RepairStatus status, String statusLabel, int step,
                                   String deviceName, DeviceCategory deviceCategory, RepairCategory primaryCategory,
                                   String customerName, Long technicianId, String technicianName,
                                   BigDecimal estimatedTotal, BigDecimal quotedTotal, BigDecimal acceptedTotal,
                                   LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record AssignRequest(@NotNull Long technicianId, @Size(max = 500) String note) {
    }

    public record AssignmentDto(Long id, Long technicianId, String technicianName, String businessName,
                                String status, Double matchScore, BigDecimal estimatedCost, String assignedBy,
                                String note, LocalDateTime createdAt, LocalDateTime endedAt) {
    }

    public record TrackingDto(RepairStatus fromStatus, RepairStatus toStatus, String label, String note,
                              String changedBy, LocalDateTime createdAt) {
    }

    /** The technician's final quotation after inspecting the device. */
    public record QuotationCreate(@NotBlank @Size(max = 1000) String inspectionFindings, Long partId,
                                  @PositiveOrZero BigDecimal partsCost,
                                  @NotNull @PositiveOrZero BigDecimal labourCost,
                                  @PositiveOrZero BigDecimal additionalCharges,
                                  @Size(max = 300) String additionalChargesNote,
                                  @Min(1) @Max(60) int estimatedDays, @Min(0) @Max(730) int warrantyDays,
                                  @Size(max = 1000) String notes) {
    }

    public record EstimateDto(Long id, Long repairRequestId, String repairTitle, Long technicianId,
                              String technicianName, String businessName, double technicianRating, Long partId,
                              String partName, BigDecimal labourCost, BigDecimal partsCost,
                              BigDecimal additionalCharges, String additionalChargesNote, BigDecimal totalCost,
                              String inspectionFindings, int estimatedDays, int warrantyDays, String notes,
                              EstimateStatus status, LocalDateTime validUntil, LocalDateTime createdAt) {
    }

    public record RepairDetailDto(RepairSummaryDto summary, String description, Set<String> symptoms,
                                  List<String> images, DeviceDto device, Double latitude, Double longitude,
                                  Integer diagnosisConfidence, List<DiagnosisFindingDto> diagnosis,
                                  CostEstimateDto costEstimate, CostComparisonDto costComparison,
                                  List<TrackingDto> tracking, List<EstimateDto> quotations,
                                  List<AssignmentDto> assignments, ReviewDto review, List<String> allowedActions) {
    }

    public record ReviewCreate(@Min(1) @Max(5) int rating, @Size(max = 1000) String comment) {
    }

    public record NoteRequest(@Size(max = 500) String note) {
    }

    public record RepairVsReplaceRequest(Long deviceModelId, DeviceCategory category,
                                         @NotNull @PositiveOrZero BigDecimal repairCost,
                                         @Positive BigDecimal replacementCost,
                                         @Min(1990) @Max(2100) Integer purchaseYear) {
    }

    public record RepairVsReplaceDto(String deviceName, String costSource,
                                     com.repairloop.service.engine.RepairReplaceCalculator.Result analysis) {
    }
}
