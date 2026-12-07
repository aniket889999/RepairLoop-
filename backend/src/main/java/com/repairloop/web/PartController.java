package com.repairloop.web;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.RepairCategory;
import com.repairloop.service.PartService;
import com.repairloop.web.dto.PartDtos.CompareRequest;
import com.repairloop.web.dto.PartDtos.CompareResponse;
import com.repairloop.web.dto.PartDtos.CompatiblePartDto;
import com.repairloop.web.dto.PartDtos.PartDto;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/parts")
@Tag(name = "Spare parts finder")
public class PartController {

    private final PartService parts;

    public PartController(PartService parts) {
        this.parts = parts;
    }

    @GetMapping("/compatible")
    @Operation(summary = "Parts compatible with a device model (verified records + spec-based fitment matching)")
    public List<CompatiblePartDto> compatible(@RequestParam Long deviceModelId,
                                              @RequestParam(required = false) RepairCategory category) {
        return parts.compatibleParts(deviceModelId, category);
    }

    @GetMapping("/search")
    public List<PartDto> search(@RequestParam(required = false) String q,
                                @RequestParam(required = false) RepairCategory category,
                                @RequestParam(required = false) DeviceCategory deviceCategory) {
        return parts.search(q, category, deviceCategory);
    }

    @GetMapping("/{id}")
    public PartDto get(@PathVariable Long id) {
        return parts.get(id);
    }

    @PostMapping("/compare")
    public CompareResponse compare(@Valid @RequestBody CompareRequest req) {
        return parts.compare(req);
    }
}
