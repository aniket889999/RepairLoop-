package com.repairloop.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.repairloop.security.CurrentUser;
import com.repairloop.service.AnalysisService;
import com.repairloop.service.PartService;
import com.repairloop.service.RepairService;
import com.repairloop.web.dto.PartDtos.CompatiblePartDto;
import com.repairloop.web.dto.RepairDtos.EstimateCreate;
import com.repairloop.web.dto.RepairDtos.EstimateDto;
import com.repairloop.web.dto.RepairDtos.NoteRequest;
import com.repairloop.web.dto.RepairDtos.RepairCreate;
import com.repairloop.web.dto.RepairDtos.RepairDetailDto;
import com.repairloop.web.dto.RepairDtos.RepairSummaryDto;
import com.repairloop.web.dto.RepairDtos.RepairVsReplaceDto;
import com.repairloop.web.dto.RepairDtos.ReviewCreate;
import com.repairloop.web.dto.TechnicianDtos.RecommendationDto;
import com.repairloop.web.dto.TechnicianDtos.ReviewDto;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/repairs")
@Tag(name = "Repair requests, quotations & tracking")
public class RepairController {

    private final RepairService repairs;
    private final AnalysisService analysis;
    private final PartService parts;

    public RepairController(RepairService repairs, AnalysisService analysis, PartService parts) {
        this.repairs = repairs;
        this.analysis = analysis;
        this.parts = parts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    public RepairDetailDto create(@Valid @RequestBody RepairCreate in) {
        return repairs.create(CurrentUser.get(), in);
    }

    @PostMapping(path = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CUSTOMER')")
    public RepairDetailDto images(@PathVariable Long id, @RequestParam("files") List<MultipartFile> files) {
        return repairs.addImages(CurrentUser.get(), id, files);
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CUSTOMER')")
    public List<RepairSummaryDto> mine() {
        return repairs.mine(CurrentUser.get().userId());
    }

    @GetMapping("/{id}")
    public RepairDetailDto detail(@PathVariable Long id) {
        return repairs.detail(CurrentUser.get(), id);
    }

    @GetMapping("/{id}/recommendations")
    public List<RecommendationDto> recommendations(@PathVariable Long id,
                                                   @RequestParam(defaultValue = "5") int limit) {
        return repairs.recommendations(CurrentUser.get(), id, Math.min(Math.max(limit, 1), 20));
    }

    @GetMapping("/{id}/compatible-parts")
    public List<CompatiblePartDto> compatibleParts(@PathVariable Long id) {
        RepairDetailDto d = repairs.detail(CurrentUser.get(), id);
        var category = d.summary().primaryCategory();
        return parts.compatibleParts(d.device().model().id(),
                category != null && category.isPartBased() ? category : null);
    }

    @GetMapping("/{id}/repair-vs-replace")
    public RepairVsReplaceDto repairVsReplace(@PathVariable Long id) {
        return analysis.forRepair(CurrentUser.get(), id);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public RepairDetailDto cancel(@PathVariable Long id, @Valid @RequestBody(required = false) NoteRequest note) {
        return repairs.cancel(CurrentUser.get(), id, note == null ? null : note.note());
    }

    @PostMapping("/{id}/estimates/{estimateId}/accept")
    @PreAuthorize("hasRole('CUSTOMER')")
    public RepairDetailDto accept(@PathVariable Long id, @PathVariable Long estimateId) {
        return repairs.acceptEstimate(CurrentUser.get(), id, estimateId);
    }

    @PostMapping("/{id}/review")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    public ReviewDto review(@PathVariable Long id, @Valid @RequestBody ReviewCreate in) {
        return repairs.review(CurrentUser.get(), id, in);
    }

    @PostMapping("/{id}/estimates")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('TECHNICIAN')")
    public EstimateDto quote(@PathVariable Long id, @Valid @RequestBody EstimateCreate in) {
        return repairs.submitEstimate(CurrentUser.get(), id, in);
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public RepairDetailDto start(@PathVariable Long id, @Valid @RequestBody(required = false) NoteRequest note) {
        return repairs.start(CurrentUser.get(), id, note == null ? null : note.note());
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public RepairDetailDto complete(@PathVariable Long id, @Valid @RequestBody(required = false) NoteRequest note) {
        return repairs.complete(CurrentUser.get(), id, note == null ? null : note.note());
    }
}
