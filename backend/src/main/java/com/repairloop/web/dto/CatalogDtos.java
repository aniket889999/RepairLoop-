package com.repairloop.web.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.RepairCategory;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class CatalogDtos {

    private CatalogDtos() {
    }

    public record EnumOption(String code, String label) {
    }

    public record DeviceModelDto(Long id, DeviceCategory category, String brand, String modelName,
                                 Integer releaseYear, BigDecimal replacementCost, Map<String, String> specs) {
    }

    public record DeviceModelUpsert(@NotNull DeviceCategory category, @NotBlank @Size(max = 60) String brand,
                                    @NotBlank @Size(max = 120) String modelName,
                                    @Min(1990) @Max(2100) Integer releaseYear,
                                    @NotNull @Positive BigDecimal replacementCost, Map<String, String> specs) {
    }

    public record SymptomDto(String code, String label) {
    }

    public record DeviceDto(Long id, String nickname, String serialNumber, Integer purchaseYear,
                            DeviceModelDto model, java.time.LocalDateTime createdAt) {
    }

    public record DeviceCreate(@NotNull Long deviceModelId, @Size(max = 80) String nickname,
                               @Size(max = 80) String serialNumber, @Min(1990) @Max(2100) Integer purchaseYear) {
    }

    public record DiagnosisPreviewRequest(Long deviceModelId, DeviceCategory category, Set<String> symptoms,
                                          @Size(max = 2000) String description) {
    }

    /**
     * One possible problem. {@code explanation} says in a sentence why it was suggested,
     * {@code evidence} lists the matched symptoms and keywords, and {@code nextSteps}
     * tells the customer what to do.
     */
    public record DiagnosisFindingDto(RepairCategory category, String label, String problem, int confidence,
                                      String confidenceLevel, boolean partBased, String explanation,
                                      List<String> evidence, List<String> nextSteps) {
    }

    public record DiagnosisRuleDto(Long id, DeviceCategory deviceCategory,
                                   @NotBlank @Size(max = 60) @jakarta.validation.constraints.Pattern(regexp = "[A-Z0-9_]+", message = "use UPPER_SNAKE_CASE") String symptomCode,
                                   @NotBlank @Size(max = 150) String symptomLabel, @NotNull RepairCategory repairCategory,
                                   @Min(1) @Max(10) int weight, @Size(max = 300) String keywords) {
    }
}
