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

    public record RepairCreate(@NotNull Long deviceId, @NotBlank @Size(max = 150) String title,
                               @NotBlank @Size(max = 2000) String description, Set<String> symptoms,
                               @DecimalMin("-90") @DecimalMax("90") Double latitude,
                               @DecimalMin("-180") @DecimalMax("180") Double longitude) {
    }

    public record RepairSummaryDto(Long id, String title, RepairStatus status, String statusLabel, int step,
                                   String deviceName, DeviceCategory deviceCategory, RepairCategory primaryCategory,
                                   String customerName, Long technicianId, String technicianName,
                                   BigDecimal acceptedTotal, int estimateCount, LocalDateTime createdAt,
                                   LocalDateTime updatedAt) {
    }

    public record TrackingDto(RepairStatus fromStatus, RepairStatus toStatus, String label, String note,
                              String changedBy, LocalDateTime createdAt) {
    }

    public record EstimateCreate(@NotNull @PositiveOrZero BigDecimal labourCost, Long partId,
                                 @PositiveOrZero BigDecimal partsCost, @Min(1) @Max(60) int estimatedDays,
                                 @Min(0) @Max(730) int warrantyDays, @Size(max = 1000) String notes) {
    }

    public record EstimateDto(Long id, Long repairRequestId, String repairTitle, Long technicianId,
                              String technicianName, String businessName, double technicianRating, Long partId,
                              String partName, BigDecimal labourCost, BigDecimal partsCost, BigDecimal totalCost,
                              int estimatedDays, int warrantyDays, String notes, EstimateStatus status,
                              LocalDateTime validUntil, LocalDateTime createdAt) {
    }

    public record RepairDetailDto(RepairSummaryDto summary, String description, Set<String> symptoms,
                                  List<String> images, DeviceDto device, Double latitude, Double longitude,
                                  Integer diagnosisConfidence, List<DiagnosisFindingDto> diagnosis,
                                  List<TrackingDto> tracking, List<EstimateDto> estimates, ReviewDto review,
                                  List<String> allowedActions) {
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

    public record OpenJobDto(RepairSummaryDto repair, String description, Set<String> symptoms, double matchScore,
                             Double distanceKm, boolean alreadyQuoted) {
    }
}
