package com.repairloop.service;

import java.math.BigDecimal;
import java.time.Year;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.common.ApiException;
import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.DeviceModel;
import com.repairloop.domain.EstimateStatus;
import com.repairloop.domain.RepairEstimate;
import com.repairloop.domain.RepairRequest;
import com.repairloop.repository.RepairEstimateRepository;
import com.repairloop.security.AuthPrincipal;
import com.repairloop.service.engine.RepairReplaceCalculator;
import com.repairloop.web.dto.RepairDtos.RepairVsReplaceDto;
import com.repairloop.web.dto.RepairDtos.RepairVsReplaceRequest;

/** Module 6: repair vs replace analyser. */
@Service
@Transactional(readOnly = true)
public class AnalysisService {

    static final BigDecimal DEFAULT_LABOUR = BigDecimal.valueOf(1000);

    private final RepairService repairs;
    private final RepairEstimateRepository estimates;
    private final PartService parts;
    private final CatalogService catalog;
    private final RepairReplaceCalculator calculator = new RepairReplaceCalculator();

    public AnalysisService(RepairService repairs, RepairEstimateRepository estimates, PartService parts,
                           CatalogService catalog) {
        this.repairs = repairs;
        this.estimates = estimates;
        this.parts = parts;
        this.catalog = catalog;
    }

    public RepairVsReplaceDto forRepair(AuthPrincipal me, Long repairId) {
        RepairRequest r = repairs.find(repairId);
        repairs.requireCanView(me, r);
        DeviceModel model = r.getDevice().getDeviceModel();

        BigDecimal cost;
        String source;
        if (r.getAcceptedEstimate() != null) {
            cost = r.getAcceptedEstimate().getTotalCost();
            source = "Approved quotation";
        } else {
            RepairEstimate pending = estimates.findByRepairRequestIdOrderByCreatedAtAsc(repairId).stream()
                    .filter(e -> e.getStatus() == EstimateStatus.PENDING).reduce((a, b) -> b).orElse(null);
            if (pending != null) {
                cost = pending.getTotalCost();
                source = "Quotation from " + pending.getTechnician().getBusinessName();
            } else if (r.getEstimatedTotalCost() != null) {
                cost = r.getEstimatedTotalCost();
                source = "Platform cost estimate (parts + labour + additional charges)";
            } else {
                BigDecimal part = r.getPrimaryCategory() != null && r.getPrimaryCategory().isPartBased()
                        ? parts.cheapestCompatiblePrice(model.getId(), r.getPrimaryCategory()).orElse(BigDecimal.ZERO)
                        : BigDecimal.ZERO;
                cost = part.add(DEFAULT_LABOUR);
                source = "Platform estimate (cheapest compatible part + standard labour)";
            }
        }
        Integer year = r.getDevice().getPurchaseYear() != null ? r.getDevice().getPurchaseYear() : model.getReleaseYear();
        return new RepairVsReplaceDto(model.displayName(), source,
                calculator.analyse(model.getCategory(), cost, model.getReplacementCost(), age(year)));
    }

    public RepairVsReplaceDto standalone(RepairVsReplaceRequest in) {
        DeviceCategory category = in.category();
        BigDecimal replacement = in.replacementCost();
        Integer year = in.purchaseYear();
        String name = "Custom device";
        if (in.deviceModelId() != null) {
            DeviceModel m = catalog.find(in.deviceModelId());
            category = m.getCategory();
            name = m.displayName();
            if (replacement == null) {
                replacement = m.getReplacementCost();
            }
            if (year == null) {
                year = m.getReleaseYear();
            }
        }
        if (category == null || replacement == null) {
            throw ApiException.badRequest("Provide a device model, or a category and replacement cost");
        }
        return new RepairVsReplaceDto(name, "Entered by user",
                calculator.analyse(category, in.repairCost(), replacement, age(year)));
    }

    static Integer age(Integer year) {
        return year == null ? null : Math.max(0, Year.now().getValue() - year);
    }
}
