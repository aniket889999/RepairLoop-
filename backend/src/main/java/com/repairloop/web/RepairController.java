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
import com.repairloop.web.dto.RepairDtos.AssignRequest;
import com.repairloop.web.dto.RepairDtos.EstimateDto;
import com.repairloop.web.dto.RepairDtos.QuotationCreate;
import com.repairloop.web.dto.RepairDtos.NoteRequest;
import com.repairloop.web.dto.RepairDtos.RepairCreate;
import com.repairloop.web.dto.RepairDtos.RepairDetailDto;
import com.repairloop.web.dto.RepairDtos.RepairSummaryDto;
import com.repairloop.web.dto.RepairDtos.RepairVsReplaceDto;
import com.repairloop.web.dto.RepairDtos.ReviewCreate;
import com.repairloop.web.dto.TechnicianDtos.RecommendationDto;
import com.repairloop.web.dto.TechnicianDtos.ReviewDto;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/repairs")
@Tag(name = "Repair requests & six-stage tracking")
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

    // ----- stage 2: technician assigned -----

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    @Operation(summary = "Assign a technician (usually one of the ranked recommendations)")
    public RepairDetailDto assign(@PathVariable Long id, @Valid @RequestBody AssignRequest in) {
        return repairs.assign(CurrentUser.get(), id, in);
    }

    @PostMapping("/{id}/decline")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Assigned technician declines the job; the request waits for another technician")
    public RepairDetailDto decline(@PathVariable Long id, @Valid @RequestBody(required = false) NoteRequest note) {
        return repairs.decline(CurrentUser.get(), id, note == null ? null : note.note());
    }

    // ----- stage 3: device inspection -----

    @PostMapping("/{id}/inspect")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public RepairDetailDto inspect(@PathVariable Long id, @Valid @RequestBody(required = false) NoteRequest note) {
        return repairs.startInspection(CurrentUser.get(), id, note == null ? null : note.note());
    }

    // ----- stage 4: quotation provided -----

    @PostMapping("/{id}/quotation")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Send the final quotation after inspection (parts + labour + additional charges)")
    public EstimateDto quote(@PathVariable Long id, @Valid @RequestBody QuotationCreate in) {
        return repairs.submitQuotation(CurrentUser.get(), id, in);
    }

    // ----- stage 5: repair in progress -----

    @PostMapping("/{id}/quotation/approve")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Approve the quotation, which starts the repair")
    public RepairDetailDto approve(@PathVariable Long id) {
        return repairs.approveQuotation(CurrentUser.get(), id);
    }

    @PostMapping("/{id}/quotation/reject")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Reject the quotation; the technician is released and another can be assigned")
    public RepairDetailDto reject(@PathVariable Long id, @Valid @RequestBody(required = false) NoteRequest note) {
        return repairs.rejectQuotation(CurrentUser.get(), id, note == null ? null : note.note());
    }

    // ----- stage 6: repair completed -----

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public RepairDetailDto complete(@PathVariable Long id, @Valid @RequestBody(required = false) NoteRequest note) {
        return repairs.complete(CurrentUser.get(), id, note == null ? null : note.note());
    }

    @PostMapping("/{id}/review")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    public ReviewDto review(@PathVariable Long id, @Valid @RequestBody ReviewCreate in) {
        return repairs.review(CurrentUser.get(), id, in);
    }
}
