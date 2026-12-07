package com.repairloop.web;

import org.springframework.web.bind.annotation.*;

import com.repairloop.service.AnalysisService;
import com.repairloop.web.dto.RepairDtos.RepairVsReplaceDto;
import com.repairloop.web.dto.RepairDtos.RepairVsReplaceRequest;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Tag(name = "Repair vs replace")
public class AnalysisController {

    private final AnalysisService analysis;

    public AnalysisController(AnalysisService analysis) {
        this.analysis = analysis;
    }

    @PostMapping("/api/analysis/repair-vs-replace")
    public RepairVsReplaceDto analyse(@Valid @RequestBody RepairVsReplaceRequest in) {
        return analysis.standalone(in);
    }
}
