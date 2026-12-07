package com.repairloop.web;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.service.CatalogService;
import com.repairloop.service.DiagnosisService;
import com.repairloop.web.dto.CatalogDtos.DeviceModelDto;
import com.repairloop.web.dto.CatalogDtos.DiagnosisFindingDto;
import com.repairloop.web.dto.CatalogDtos.DiagnosisPreviewRequest;
import com.repairloop.web.dto.CatalogDtos.EnumOption;
import com.repairloop.web.dto.CatalogDtos.SymptomDto;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Tag(name = "Catalog & diagnosis")
public class CatalogController {

    private final CatalogService catalog;
    private final DiagnosisService diagnosis;

    public CatalogController(CatalogService catalog, DiagnosisService diagnosis) {
        this.catalog = catalog;
        this.diagnosis = diagnosis;
    }

    @GetMapping("/api/catalog/device-categories")
    public List<EnumOption> deviceCategories() {
        return catalog.deviceCategories();
    }

    @GetMapping("/api/catalog/repair-categories")
    public List<EnumOption> repairCategories() {
        return catalog.repairCategories();
    }

    @GetMapping("/api/catalog/brands")
    public List<String> brands(@RequestParam DeviceCategory category) {
        return catalog.brands(category);
    }

    @GetMapping("/api/catalog/models")
    public List<DeviceModelDto> models(@RequestParam(required = false) DeviceCategory category,
                                       @RequestParam(required = false) String brand) {
        return catalog.models(category, brand);
    }

    @GetMapping("/api/catalog/models/{id}")
    public DeviceModelDto model(@PathVariable Long id) {
        return catalog.model(id);
    }

    @GetMapping("/api/catalog/symptoms")
    public List<SymptomDto> symptoms(@RequestParam DeviceCategory category) {
        return catalog.symptoms(category);
    }

    /** Module 2: live diagnosis preview while the customer fills in the form. */
    @PostMapping("/api/diagnosis/preview")
    public List<DiagnosisFindingDto> preview(@Valid @RequestBody DiagnosisPreviewRequest req) {
        return diagnosis.preview(req);
    }
}
