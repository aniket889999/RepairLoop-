
package com.repairloop.controller;

import com.repairloop.dto.CreateRepairRequest;
import com.repairloop.dto.UpdateRepairStatusRequest;
import com.repairloop.entity.RepairRequest;
import com.repairloop.entity.RepairStatusHistory;
import com.repairloop.service.RepairRequestService;
import com.repairloop.service.RepairStatusHistoryService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/repairs")
public class RepairRequestController {

    private final RepairRequestService repairRequestService;
    private final RepairStatusHistoryService repairStatusHistoryService;

    public RepairRequestController(
            RepairRequestService repairRequestService,
            RepairStatusHistoryService repairStatusHistoryService) {

        this.repairRequestService = repairRequestService;
        this.repairStatusHistoryService = repairStatusHistoryService;
    }

    // Create a repair request for the authenticated customer
    @PostMapping
    public ResponseEntity<?> createRepairRequest(
            @Valid @RequestBody CreateRepairRequest request,
            Authentication authentication) {

        Long userId = getAuthenticatedUserId(authentication);

        RepairRequest repairRequest = new RepairRequest();
        repairRequest.setUserId(userId);
        repairRequest.setDeviceType(request.getDeviceType());
        repairRequest.setBrand(request.getBrand());
        repairRequest.setModel(request.getModel());
        repairRequest.setProblemDescription(
                request.getProblemDescription());

        try {
            RepairRequest saved =
                    repairRequestService.createRepairRequest(repairRequest);

            return ResponseEntity.status(HttpStatus.CREATED).body(saved);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", exception.getMessage()));
        }
    }

    // Customers can view their own repair requests
    @GetMapping
    public ResponseEntity<List<RepairRequest>> getMyRepairRequests(
            Authentication authentication) {

        Long userId = getAuthenticatedUserId(authentication);

        List<RepairRequest> requests =
                repairRequestService.getRequestsByUserId(userId);

        return ResponseEntity.ok(requests);
    }

    // Staff and administrators can view all repair requests
    @GetMapping("/all")
    public ResponseEntity<?> getAllRepairRequests(
            Authentication authentication) {

        if (!isStaffOrAdmin(authentication)) {
            return forbidden(
                    "Only authorized staff can view all repair requests.");
        }

        return ResponseEntity.ok(
                repairRequestService.getAllRepairRequests());
    }

    // Staff and administrators can view technicians
    @GetMapping("/technicians")
    public ResponseEntity<?> getTechnicians(
            Authentication authentication) {

        if (!isStaffOrAdmin(authentication)) {
            return forbidden(
                    "Only staff or administrators can view technicians.");
        }

        return ResponseEntity.ok(
                repairRequestService.getAllTechnicians());
    }

    // Assign a technician to a repair request
    // Request body: { "technicianId": 7 }
    @PatchMapping("/{repairId}/technician")
    public ResponseEntity<?> assignTechnician(
            @PathVariable Long repairId,
            @RequestBody Map<String, Long> body,
            Authentication authentication) {

        if (!isStaffOrAdmin(authentication)) {
            return forbidden(
                    "Only staff or administrators can assign technicians.");
        }

        if (body == null || body.get("technicianId") == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "technicianId is required."));
        }

        try {
            RepairRequest updated =
                    repairRequestService.assignTechnician(
                            repairId, body.get("technicianId"));

            return ResponseEntity.ok(updated);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", exception.getMessage()));
        }
    }

    // Staff and administrators can update repair status
    @PatchMapping("/{repairId}/status")
    public ResponseEntity<?> updateRepairStatus(
            @PathVariable Long repairId,
            @Valid @RequestBody UpdateRepairStatusRequest request,
            Authentication authentication) {

        if (!isStaffOrAdmin(authentication)) {
            return forbidden(
                    "Only authorized staff can update repair status.");
        }

        try {
            Long staffUserId = getAuthenticatedUserId(authentication);

            RepairRequest updated =
                    repairRequestService.updateRepairStatus(
                            repairId,
                            request.getStatus(),
                            staffUserId);

            return ResponseEntity.ok(updated);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", exception.getMessage()));

        } catch (IllegalStateException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", exception.getMessage()));
        }
    }

    // Staff and administrators can update repair cost and expected date
    // Body:
    // {
    //   "estimatedCost": "1500.00",
    //   "estimatedCompletionDate": "2026-11-05"
    // }
    @PatchMapping("/{repairId}/estimate")
    public ResponseEntity<?> updateRepairEstimate(
            @PathVariable Long repairId,
            @RequestBody Map<String, String> body,
            Authentication authentication) {

        if (!isStaffOrAdmin(authentication)) {
            return forbidden(
                    "Only staff or administrators can update repair estimates.");
        }

        if (body == null
                || body.get("estimatedCost") == null
                || body.get("estimatedCompletionDate") == null) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "error",
                            "estimatedCost and estimatedCompletionDate are required."));
        }

        try {
            BigDecimal estimatedCost =
                    new BigDecimal(body.get("estimatedCost"));

            LocalDate estimatedCompletionDate =
                    LocalDate.parse(body.get("estimatedCompletionDate"));

            RepairRequest updated =
                    repairRequestService.updateRepairEstimate(
                            repairId,
                            estimatedCost,
                            estimatedCompletionDate);

            return ResponseEntity.ok(updated);

        } catch (NumberFormatException
                | DateTimeParseException exception) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "error",
                            "Enter a valid estimated cost and date in YYYY-MM-DD format."));

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", exception.getMessage()));
        }
    }

    // Get status history for a repair request
    // Customers can view their own history; staff/admin can view any repair.
    @GetMapping("/{repairId}/history")
    public ResponseEntity<?> getRepairStatusHistory(
            @PathVariable Long repairId,
            Authentication authentication) {

        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Authentication is required."));
        }

        try {
            Long userId = getAuthenticatedUserId(authentication);

            List<RepairStatusHistory> history;

            if (isStaffOrAdmin(authentication)) {
                history = repairStatusHistoryService
                        .getHistoryForStaff(repairId);
            } else {
                history = repairStatusHistoryService
                        .getHistoryForCustomer(repairId, userId);
            }

            return ResponseEntity.ok(history);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", exception.getMessage()));

        } catch (SecurityException exception) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", exception.getMessage()));

        } catch (IllegalStateException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", exception.getMessage()));
        }
    }

    // Shared authorization check
    private boolean isStaffOrAdmin(Authentication authentication) {

        if (authentication == null) {
            return false;
        }

        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role ->
                        role.equals("ROLE_STAFF")
                                || role.equals("ROLE_ADMIN"));
    }

    // Read the authenticated user's ID from the security principal
    private Long getAuthenticatedUserId(Authentication authentication) {

        if (authentication == null
                || !(authentication.getPrincipal() instanceof Long)) {

            throw new IllegalStateException(
                    "Unable to identify the authenticated user.");
        }

        return (Long) authentication.getPrincipal();
    }

    // Shared forbidden response
    private ResponseEntity<Map<String, String>> forbidden(
            String message) {

        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error", message));
    }
}
