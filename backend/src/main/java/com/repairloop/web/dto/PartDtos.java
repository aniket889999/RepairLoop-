package com.repairloop.web.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.PartQuality;
import com.repairloop.domain.RepairCategory;
import com.repairloop.service.engine.CompatibilityMatcher.MatchType;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class PartDtos {

    private PartDtos() {
    }

    public record PartDto(Long id, String name, String partNumber, RepairCategory category, String categoryLabel,
                          DeviceCategory deviceCategory, String brand, PartQuality quality, BigDecimal price,
                          int stock, String supplierName, int warrantyMonths, String description,
                          Map<String, String> specs) {
    }

    public record PartUpsert(@NotBlank @Size(max = 150) String name, @NotBlank @Size(max = 60) String partNumber,
                             @NotNull RepairCategory category, @NotNull DeviceCategory deviceCategory,
                             @Size(max = 60) String brand, @NotNull PartQuality quality,
                             @NotNull @Positive BigDecimal price, @Min(0) int stock,
                             @Size(max = 100) String supplierName, @Min(0) int warrantyMonths,
                             @Size(max = 1000) String description, Map<String, String> specs) {
    }

    /** availability is IN_STOCK, LOW_STOCK (3 or fewer left) or OUT_OF_STOCK. */
    public record CompatiblePartDto(PartDto part, MatchType matchType, int matchScore, List<String> reasons,
                                    boolean inStock, String availability) {
    }

    /** Price comparison across the compatible parts of one repair type. */
    public record PriceStat(RepairCategory category, String label, int options, BigDecimal min, BigDecimal max,
                            BigDecimal average, Long cheapestPartId, Long longestWarrantyPartId) {
    }

    /** Filtered finder result: only parts that fit the chosen model are ever returned. */
    public record PartFinderResult(Long deviceModelId, String deviceModelName, int totalCompatible,
                                   List<CompatiblePartDto> parts, List<PriceStat> priceComparison) {
    }

    public record CompareRequest(@NotEmpty @Size(max = 4) List<Long> partIds, Long deviceModelId) {
    }

    public record CompareResponse(List<PartDto> parts, List<String> specKeys, Long cheapestPartId,
                                  Long longestWarrantyPartId, Map<Long, CompatiblePartDto> fitment) {
    }

    public record CompatibilityDto(Long id, Long deviceModelId, String deviceModelName, Long partId,
                                   String partName, String partNumber, boolean verified, String notes) {
    }

    public record CompatibilityUpsert(@NotNull Long deviceModelId, @NotNull Long partId, boolean verified,
                                      @Size(max = 300) String notes) {
    }
}
