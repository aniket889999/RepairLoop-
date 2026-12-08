package com.repairloop.web;

import org.springframework.web.bind.annotation.*;

import com.repairloop.service.AnalysisService;
import com.repairloop.service.CostEstimateService;
import com.repairloop.service.ImpactService;
import com.repairloop.web.dto.ImpactDtos.ImpactDto;
import com.repairloop.web.dto.RepairDtos.CostEstimateDto;
import com.repairloop.web.dto.RepairDtos.CostEstimateRequest;
import com.repairloop.web.dto.RepairDtos.RepairVsReplaceDto;
import com.repairloop.web.dto.RepairDtos.RepairVsReplaceRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Tag(name = "Cost estimate, repair vs replace & impact")
public class AnalysisController {

    private final AnalysisService analysis;
    private final CostEstimateService costs;
    private final ImpactService impact;

    public AnalysisController(AnalysisService analysis, CostEstimateService costs, ImpactService impact) {
        this.analysis = analysis;
        this.costs = costs;
        this.impact = impact;
    }

    @PostMapping("/api/analysis/repair-vs-replace")
    public RepairVsReplaceDto analyse(@Valid @RequestBody RepairVsReplaceRequest in) {
        return analysis.standalone(in);
    }

    @PostMapping("/api/analysis/cost-estimate")
    @Operation(summary = "Estimate parts + labour + additional charges before submitting a repair request")
    public CostEstimateDto costEstimate(@Valid @RequestBody CostEstimateRequest in) {
        return costs.preview(in);
    }

    @GetMapping("/api/impact")
    @Operation(summary = "E-waste impact dashboard from completed repairs (weights and CO2e are estimates)")
    public ImpactDto impact() {
        return impact.impact();
    }
}
