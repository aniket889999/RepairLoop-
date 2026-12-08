package com.repairloop.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.RepairCategory;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class TechnicianDtos {

    private TechnicianDtos() {
    }

    public record TechnicianDto(Long id, Long userId, String name, String businessName, String bio, String city,
                                Double latitude, Double longitude, int yearsExperience, BigDecimal labourRate,
                                boolean available, int maxActiveJobs, boolean verified, double avgRating,
                                int ratingCount, int completedJobs, Set<RepairCategory> skills,
                                Set<DeviceCategory> deviceCategories) {
    }

    public record TechnicianUpdate(@NotBlank @Size(max = 120) String businessName, @Size(max = 1000) String bio,
                                   @Size(max = 80) String city,
                                   @DecimalMin("-90") @DecimalMax("90") Double latitude,
                                   @DecimalMin("-180") @DecimalMax("180") Double longitude,
                                   @Min(0) @Max(60) int yearsExperience, @NotNull @PositiveOrZero BigDecimal labourRate,
                                   boolean available, @Min(1) @Max(50) int maxActiveJobs,
                                   Set<RepairCategory> skills, Set<DeviceCategory> deviceCategories) {
    }

    /**
     * A ranked technician for a repair request.
     *
     * @param estimatedCost this technician's estimated charge (cost estimator with their labour rate)
     * @param reasons       plain-language reasons for the ranking
     */
    public record RecommendationDto(int rank, TechnicianDto technician, double score, Map<String, Double> breakdown,
                                    Double distanceKm, BigDecimal estimatedCost, List<String> reasons,
                                    int activeJobs) {
    }

    public record ReviewDto(Long id, int rating, String comment, String customerName, LocalDateTime createdAt) {
    }

    public record TechnicianProfileDto(TechnicianDto technician, List<ReviewDto> reviews) {
    }
}
