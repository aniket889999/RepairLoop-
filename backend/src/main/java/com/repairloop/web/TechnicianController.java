package com.repairloop.web;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.RepairCategory;
import com.repairloop.security.CurrentUser;
import com.repairloop.service.RepairService;
import com.repairloop.service.TechnicianService;
import com.repairloop.web.dto.RepairDtos.EstimateDto;
import com.repairloop.web.dto.RepairDtos.OpenJobDto;
import com.repairloop.web.dto.RepairDtos.RepairSummaryDto;
import com.repairloop.web.dto.TechnicianDtos.TechnicianDto;
import com.repairloop.web.dto.TechnicianDtos.TechnicianProfileDto;
import com.repairloop.web.dto.TechnicianDtos.TechnicianUpdate;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Tag(name = "Technicians")
public class TechnicianController {

    private final TechnicianService technicians;
    private final RepairService repairs;

    public TechnicianController(TechnicianService technicians, RepairService repairs) {
        this.technicians = technicians;
        this.repairs = repairs;
    }

    // ----- public directory -----

    @GetMapping("/api/technicians")
    public List<TechnicianDto> list(@RequestParam(required = false) DeviceCategory deviceCategory,
                                    @RequestParam(required = false) RepairCategory skill) {
        return technicians.list(deviceCategory, skill);
    }

    @GetMapping("/api/technicians/{id}")
    public TechnicianProfileDto profile(@PathVariable Long id) {
        return technicians.profile(id);
    }

    // ----- technician workspace -----

    @GetMapping("/api/technician/me")
    public TechnicianDto me() {
        return technicians.me(CurrentUser.get().userId());
    }

    @PutMapping("/api/technician/me")
    public TechnicianDto update(@Valid @RequestBody TechnicianUpdate in) {
        return technicians.update(CurrentUser.get().userId(), in);
    }

    @GetMapping("/api/technician/jobs/open")
    public List<OpenJobDto> openJobs() {
        return technicians.openJobs(CurrentUser.get().userId());
    }

    @GetMapping("/api/technician/jobs/assigned")
    public List<RepairSummaryDto> assigned() {
        return repairs.assigned(CurrentUser.get().userId());
    }

    @GetMapping("/api/technician/estimates")
    public List<EstimateDto> estimates() {
        return repairs.myEstimates(CurrentUser.get().userId());
    }

    @PostMapping("/api/technician/estimates/{id}/withdraw")
    public EstimateDto withdraw(@PathVariable Long id) {
        return repairs.withdrawEstimate(CurrentUser.get(), id);
    }
}
