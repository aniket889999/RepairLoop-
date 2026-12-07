package com.repairloop.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.repairloop.common.ApiException;
import com.repairloop.domain.Role;
import com.repairloop.domain.User;
import com.repairloop.repository.TechnicianRepository;
import com.repairloop.repository.UserRepository;
import com.repairloop.security.CurrentUser;
import com.repairloop.service.CatalogService;
import com.repairloop.service.DtoMapper;
import com.repairloop.service.PartService;
import com.repairloop.service.RepairService;
import com.repairloop.service.StatsService;
import com.repairloop.service.TechnicianService;
import com.repairloop.web.dto.AdminDtos.StatsDto;
import com.repairloop.web.dto.AdminDtos.UserAdminUpdate;
import com.repairloop.web.dto.AuthDtos.UserDto;
import com.repairloop.web.dto.CatalogDtos.DeviceModelDto;
import com.repairloop.web.dto.CatalogDtos.DeviceModelUpsert;
import com.repairloop.web.dto.CatalogDtos.DiagnosisRuleDto;
import com.repairloop.web.dto.PartDtos.CompatibilityDto;
import com.repairloop.web.dto.PartDtos.CompatibilityUpsert;
import com.repairloop.web.dto.PartDtos.PartDto;
import com.repairloop.web.dto.PartDtos.PartUpsert;
import com.repairloop.web.dto.RepairDtos.RepairSummaryDto;
import com.repairloop.web.dto.TechnicianDtos.TechnicianDto;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** Module 7: administration. Secured by URL rule /api/admin/** -> ADMIN. */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Administration")
public class AdminController {

    private final StatsService stats;
    private final UserRepository users;
    private final TechnicianRepository technicianRepo;
    private final TechnicianService technicians;
    private final CatalogService catalog;
    private final PartService parts;
    private final RepairService repairs;

    public AdminController(StatsService stats, UserRepository users, TechnicianRepository technicianRepo,
                           TechnicianService technicians, CatalogService catalog, PartService parts,
                           RepairService repairs) {
        this.stats = stats;
        this.users = users;
        this.technicianRepo = technicianRepo;
        this.technicians = technicians;
        this.catalog = catalog;
        this.parts = parts;
        this.repairs = repairs;
    }

    @GetMapping("/stats")
    public StatsDto stats() {
        return stats.stats();
    }

    // ----- users -----

    @GetMapping("/users")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public List<UserDto> users() {
        return users.findAll().stream().map(u -> DtoMapper.user(u, null)).toList();
    }

    @PatchMapping("/users/{id}")
    @org.springframework.transaction.annotation.Transactional
    public UserDto updateUser(@PathVariable Long id, @RequestBody UserAdminUpdate in) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User", id));
        if (u.getId().equals(CurrentUser.get().userId())) {
            throw ApiException.badRequest("You cannot change your own account here");
        }
        if (in.enabled() != null) {
            u.setEnabled(in.enabled());
            if (in.enabled()) {           // re-enabling also clears a brute-force lock
                u.setLockedUntil(null);
                u.setFailedLoginAttempts(0);
            }
        }
        if (in.role() != null && in.role() != u.getRole()) {
            if (u.getRole() == Role.TECHNICIAN || in.role() == Role.TECHNICIAN) {
                throw ApiException.badRequest("Technician accounts are created through registration");
            }
            u.setRole(in.role());
        }
        return DtoMapper.user(u, null);
    }

    // ----- technicians -----

    @GetMapping("/technicians")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public List<TechnicianDto> technicians() {
        return technicianRepo.findAllByOrderByIdAsc().stream().map(DtoMapper::technician).toList();
    }

    @PatchMapping("/technicians/{id}/verify")
    public TechnicianDto verify(@PathVariable Long id, @RequestParam(defaultValue = "true") boolean verified) {
        return technicians.setVerified(id, verified);
    }

    // ----- device models -----

    @PostMapping("/device-models")
    @ResponseStatus(HttpStatus.CREATED)
    public DeviceModelDto createModel(@Valid @RequestBody DeviceModelUpsert in) {
        return catalog.saveModel(null, in);
    }

    @PutMapping("/device-models/{id}")
    public DeviceModelDto updateModel(@PathVariable Long id, @Valid @RequestBody DeviceModelUpsert in) {
        return catalog.saveModel(id, in);
    }

    @DeleteMapping("/device-models/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteModel(@PathVariable Long id) {
        catalog.deleteModel(id);
    }

    // ----- parts -----

    @PostMapping("/parts")
    @ResponseStatus(HttpStatus.CREATED)
    public PartDto createPart(@Valid @RequestBody PartUpsert in) {
        return parts.save(null, in);
    }

    @PutMapping("/parts/{id}")
    public PartDto updatePart(@PathVariable Long id, @Valid @RequestBody PartUpsert in) {
        return parts.save(id, in);
    }

    @DeleteMapping("/parts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePart(@PathVariable Long id) {
        parts.delete(id);
    }

    // ----- compatibility -----

    @GetMapping("/compatibility")
    public List<CompatibilityDto> compatibility(@RequestParam(required = false) Long deviceModelId) {
        return parts.compatibilityRecords(deviceModelId);
    }

    @PostMapping("/compatibility")
    public CompatibilityDto saveCompatibility(@Valid @RequestBody CompatibilityUpsert in) {
        return parts.saveCompatibility(in);
    }

    @DeleteMapping("/compatibility/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCompatibility(@PathVariable Long id) {
        parts.deleteCompatibility(id);
    }

    // ----- diagnosis rules -----

    @GetMapping("/diagnosis-rules")
    public List<DiagnosisRuleDto> rules() {
        return catalog.rules();
    }

    @PostMapping("/diagnosis-rules")
    @ResponseStatus(HttpStatus.CREATED)
    public DiagnosisRuleDto createRule(@Valid @RequestBody DiagnosisRuleDto in) {
        return catalog.saveRule(null, in);
    }

    @PutMapping("/diagnosis-rules/{id}")
    public DiagnosisRuleDto updateRule(@PathVariable Long id, @Valid @RequestBody DiagnosisRuleDto in) {
        return catalog.saveRule(id, in);
    }

    @DeleteMapping("/diagnosis-rules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRule(@PathVariable Long id) {
        catalog.deleteRule(id);
    }

    // ----- repairs -----

    @GetMapping("/repairs")
    public List<RepairSummaryDto> repairs() {
        return repairs.all();
    }
}
