package com.repairloop.service;

import java.util.EnumSet;
import java.util.List;
import java.util.TreeMap;

import com.repairloop.domain.Compatibility;
import com.repairloop.domain.Device;
import com.repairloop.domain.DeviceModel;
import com.repairloop.domain.DiagnosisResult;
import com.repairloop.domain.DiagnosisRule;
import com.repairloop.domain.Notification;
import com.repairloop.domain.Part;
import com.repairloop.domain.RepairEstimate;
import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairTracking;
import com.repairloop.domain.RepairCategory;
import com.repairloop.domain.Review;
import com.repairloop.domain.Technician;
import com.repairloop.domain.TechnicianAssignment;
import com.repairloop.domain.User;
import com.repairloop.service.engine.DiagnosisEngine;
import com.repairloop.web.dto.AdminDtos.NotificationDto;
import com.repairloop.web.dto.AuthDtos.UserDto;
import com.repairloop.web.dto.CatalogDtos.DeviceDto;
import com.repairloop.web.dto.CatalogDtos.DeviceModelDto;
import com.repairloop.web.dto.CatalogDtos.DiagnosisFindingDto;
import com.repairloop.web.dto.CatalogDtos.DiagnosisRuleDto;
import com.repairloop.web.dto.PartDtos.CompatibilityDto;
import com.repairloop.web.dto.PartDtos.PartDto;
import com.repairloop.web.dto.RepairDtos.AssignmentDto;
import com.repairloop.web.dto.RepairDtos.EstimateDto;
import com.repairloop.web.dto.RepairDtos.RepairSummaryDto;
import com.repairloop.web.dto.RepairDtos.TrackingDto;
import com.repairloop.web.dto.TechnicianDtos.ReviewDto;
import com.repairloop.web.dto.TechnicianDtos.TechnicianDto;

/** Entity to DTO conversion. Call inside a transaction (lazy associations). */
public final class DtoMapper {

    private DtoMapper() {
    }

    public static UserDto user(User u, Long technicianId) {
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getPhone(), u.getRole(), u.isEnabled(),
                u.getCreatedAt(), technicianId);
    }

    public static DeviceModelDto model(DeviceModel m) {
        return new DeviceModelDto(m.getId(), m.getCategory(), m.getBrand(), m.getModelName(), m.getReleaseYear(),
                m.getReplacementCost(), new TreeMap<>(m.getSpecs()));
    }

    public static DeviceDto device(Device d) {
        return new DeviceDto(d.getId(), d.getNickname(), d.getSerialNumber(), d.getPurchaseYear(),
                model(d.getDeviceModel()), d.getCreatedAt());
    }

    public static PartDto part(Part p) {
        return new PartDto(p.getId(), p.getName(), p.getPartNumber(), p.getCategory(), p.getCategory().getLabel(),
                p.getDeviceCategory(), p.getBrand(), p.getQuality(), p.getPrice(), p.getStock(), p.getSupplierName(),
                p.getWarrantyMonths(), p.getDescription(), new TreeMap<>(p.getSpecs()));
    }

    public static CompatibilityDto compatibility(Compatibility c) {
        return new CompatibilityDto(c.getId(), c.getDeviceModel().getId(), c.getDeviceModel().displayName(),
                c.getPart().getId(), c.getPart().getName(), c.getPart().getPartNumber(), c.isVerified(),
                c.getNotes());
    }

    public static TechnicianDto technician(Technician t) {
        return new TechnicianDto(t.getId(), t.getUser().getId(), t.getUser().getFullName(), t.getBusinessName(),
                t.getBio(), t.getCity(), t.getLatitude(), t.getLongitude(), t.getYearsExperience(),
                t.getLabourRate(), t.isAvailable(), t.getMaxActiveJobs(), t.isVerified(),
                Math.round(t.getAvgRating() * 10) / 10.0, t.getRatingCount(), t.getCompletedJobs(),
                t.getSkills().isEmpty() ? EnumSet.noneOf(com.repairloop.domain.RepairCategory.class) : EnumSet.copyOf(t.getSkills()),
                t.getDeviceCategories().isEmpty() ? EnumSet.noneOf(com.repairloop.domain.DeviceCategory.class) : EnumSet.copyOf(t.getDeviceCategories()));
    }

    public static ReviewDto review(Review r) {
        return new ReviewDto(r.getId(), r.getRating(), r.getComment(), r.getCustomer().getFullName(),
                r.getCreatedAt());
    }

    /** @param quotedTotal total of the current quotation, if any */
    public static RepairSummaryDto summary(RepairRequest r, java.math.BigDecimal quotedTotal) {
        Technician t = r.getAssignedTechnician();
        RepairEstimate accepted = r.getAcceptedEstimate();
        return new RepairSummaryDto(r.getId(), r.getTitle(), r.getStatus(), r.getStatus().getLabel(),
                r.getStatus().getStep(), r.getDevice().getDeviceModel().displayName(),
                r.getDevice().getDeviceModel().getCategory(), r.getPrimaryCategory(), r.getCustomer().getFullName(),
                t == null ? null : t.getId(), t == null ? null : t.getBusinessName(), r.getEstimatedTotalCost(),
                quotedTotal, accepted == null ? null : accepted.getTotalCost(), r.getCreatedAt(), r.getUpdatedAt());
    }

    public static AssignmentDto assignment(TechnicianAssignment a) {
        Technician t = a.getTechnician();
        return new AssignmentDto(a.getId(), t.getId(), t.getUser().getFullName(), t.getBusinessName(),
                a.getStatus().name(), a.getMatchScore(), a.getEstimatedCost(),
                a.getAssignedBy() == null ? "RepairLoop (automatic)" : a.getAssignedBy().getFullName(), a.getNote(),
                a.getCreatedAt(), a.getEndedAt());
    }

    public static TrackingDto tracking(RepairTracking t) {
        return new TrackingDto(t.getFromStatus(), t.getToStatus(), t.getToStatus().getLabel(), t.getNote(),
                t.getChangedBy() == null ? "RepairLoop (automatic)" : t.getChangedBy().getFullName(),
                t.getCreatedAt());
    }

    public static EstimateDto estimate(RepairEstimate e) {
        Technician t = e.getTechnician();
        return new EstimateDto(e.getId(), e.getRepairRequest().getId(), e.getRepairRequest().getTitle(), t.getId(),
                t.getUser().getFullName(), t.getBusinessName(), Math.round(t.getAvgRating() * 10) / 10.0,
                e.getPart() == null ? null : e.getPart().getId(), e.getPart() == null ? null : e.getPart().getName(),
                e.getLabourCost(), e.getPartsCost(), e.getAdditionalCharges(), e.getAdditionalChargesNote(),
                e.getTotalCost(), e.getInspectionFindings(), e.getEstimatedDays(), e.getWarrantyDays(),
                e.getNotes(), e.getStatus(), e.getValidUntil(), e.getCreatedAt());
    }

    public static List<DiagnosisFindingDto> findings(List<DiagnosisEngine.Finding> findings) {
        List<DiagnosisFindingDto> out = new java.util.ArrayList<>();
        for (int i = 0; i < findings.size(); i++) {
            DiagnosisEngine.Finding f = findings.get(i);
            out.add(finding(f.category(), f.confidence(), f.evidence(), i + 1));
        }
        return out;
    }

    public static List<DiagnosisFindingDto> storedFindings(List<DiagnosisResult> results) {
        return results.stream().map(d -> finding(d.getRepairCategory(), d.getConfidence(),
                List.of(d.getEvidence().split(" \\| ")), d.getRankNo())).toList();
    }

    static DiagnosisFindingDto finding(RepairCategory c, int confidence, List<String> evidence, int rank) {
        String level = confidence >= 60 ? "HIGH" : confidence >= 30 ? "MEDIUM" : "LOW";
        String explanation;
        if (c == RepairCategory.GENERAL_INSPECTION && evidence.stream().anyMatch(e -> e.startsWith("No rule"))) {
            explanation = "None of the diagnosis rules matched the symptoms or description, so a general "
                    + "inspection is suggested.";
        } else {
            explanation = (rank == 1 ? "Most likely problem: " : "Possible problem #" + rank + ": ")
                    + c.getProblem().toLowerCase() + ". It matched " + evidence.size() + " of your inputs and holds "
                    + confidence + "% of the total rule score.";
        }
        List<String> steps = new java.util.ArrayList<>(c.getNextSteps());
        if (rank == 1 && confidence < 30) {
            steps.add(0, "Confidence is low: add more symptoms or details, or let a technician inspect the device");
        }
        return new DiagnosisFindingDto(c, c.getLabel(), c.getProblem(), confidence, level, c.isPartBased(),
                explanation, evidence, steps);
    }

    public static DiagnosisRuleDto rule(DiagnosisRule r) {
        return new DiagnosisRuleDto(r.getId(), r.getDeviceCategory(), r.getSymptomCode(), r.getSymptomLabel(),
                r.getRepairCategory(), r.getWeight(), r.getKeywords());
    }

    public static NotificationDto notification(Notification n) {
        return new NotificationDto(n.getId(), n.getTitle(), n.getMessage(), n.getLink(), n.isRead(),
                n.getCreatedAt());
    }
}
