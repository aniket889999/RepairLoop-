package com.repairloop.service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.common.ApiException;
import com.repairloop.config.AppProperties;
import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.DeviceModel;
import com.repairloop.domain.RepairCategory;
import com.repairloop.domain.RepairEstimate;
import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.Technician;
import com.repairloop.repository.TechnicianRepository;
import com.repairloop.service.engine.CostEstimator;
import com.repairloop.service.engine.CostEstimator.Comparison;
import com.repairloop.service.engine.CostEstimator.Estimate;
import com.repairloop.service.engine.DiagnosisEngine.Finding;
import com.repairloop.web.dto.PartDtos.CompatiblePartDto;
import com.repairloop.web.dto.RepairDtos.CostComparisonDto;
import com.repairloop.web.dto.RepairDtos.CostEstimateDto;
import com.repairloop.web.dto.RepairDtos.CostEstimateRequest;
import com.repairloop.web.dto.RepairDtos.CostLineComparison;
import com.repairloop.web.dto.RepairDtos.CostLineDto;

/**
 * Repair cost estimator: spare-parts cost + technician labour + additional charges,
 * calculated before the customer confirms, and compared with the final quotation.
 */
@Service
@Transactional(readOnly = true)
public class CostEstimateService {

    private final PartService parts;
    private final CatalogService catalog;
    private final DiagnosisService diagnosis;
    private final TechnicianRepository technicians;
    private final AppProperties props;
    private final CostEstimator estimator = new CostEstimator();

    public CostEstimateService(PartService parts, CatalogService catalog, DiagnosisService diagnosis,
                               TechnicianRepository technicians, AppProperties props) {
        this.parts = parts;
        this.catalog = catalog;
        this.diagnosis = diagnosis;
        this.technicians = technicians;
        this.props = props;
    }

    /** Public preview: diagnoses the symptoms if no repair category is given. */
    public CostEstimateDto preview(CostEstimateRequest req) {
        if (req.deviceModelId() == null) {
            throw ApiException.badRequest("Choose a device model");
        }
        DeviceModel model = catalog.find(req.deviceModelId());
        RepairCategory category = req.repairCategory();
        if (category == null) {
            List<Finding> findings = diagnosis.run(model.getCategory(),
                    req.symptoms() == null ? Set.of() : req.symptoms(), req.description());
            category = findings.get(0).category();
        }
        Technician tech = req.technicianId() == null ? null : technicians.findById(req.technicianId())
                .orElseThrow(() -> ApiException.notFound("Technician", req.technicianId()));
        return tech == null ? estimate(model, category, req.partId()) : forTechnician(model, category, req.partId(), tech);
    }

    /** Estimate at the market labour rate (median of matching technicians). */
    public CostEstimateDto estimate(DeviceModel model, RepairCategory category, Long partId) {
        return calculate(model, category, partId, marketRate(model.getCategory(), category),
                "median rate of matching technicians");
    }

    /** Estimate at one technician's labour rate. */
    public CostEstimateDto forTechnician(DeviceModel model, RepairCategory category, Long partId, Technician t) {
        return calculate(model, category, partId, t.getLabourRate(), t.getBusinessName() + "'s rate");
    }

    /** The request's stored estimate, or null if none was stored. */
    public CostEstimateDto stored(RepairRequest r) {
        if (r.getEstimatedTotalCost() == null) {
            return null;
        }
        return estimate(r.getDevice().getDeviceModel(), r.getPrimaryCategory(),
                r.getEstimatedPart() == null ? null : r.getEstimatedPart().getId());
    }

    public CostComparisonDto compare(RepairRequest r, RepairEstimate q) {
        if (r.getEstimatedTotalCost() == null || q == null) {
            return null;
        }
        Comparison c = estimator.compare(r.getEstimatedTotalCost(), q.getTotalCost());
        return new CostComparisonDto(c.estimated(), c.quoted(), c.difference(), c.differencePct(), c.verdict(),
                c.explanation(), List.of(
                        new CostLineComparison("Spare parts", r.getEstimatedPartsCost(), q.getPartsCost()),
                        new CostLineComparison("Labour", r.getEstimatedLabourCost(), q.getLabourCost()),
                        new CostLineComparison("Additional charges", r.getEstimatedAdditionalCost(),
                                q.getAdditionalCharges()),
                        new CostLineComparison("Total", r.getEstimatedTotalCost(), q.getTotalCost())));
    }

    /** Median labour rate of available technicians for this device type (and skill, when possible). */
    public BigDecimal marketRate(DeviceCategory device, RepairCategory skill) {
        List<Technician> pool = technicians.findAllActive().stream()
                .filter(t -> t.getDeviceCategories().contains(device)).toList();
        List<Technician> skilled = pool.stream().filter(t -> skill != null && t.getSkills().contains(skill)).toList();
        List<BigDecimal> rates = (skilled.isEmpty() ? pool : skilled).stream().map(Technician::getLabourRate)
                .sorted().toList();
        if (rates.isEmpty()) {
            return BigDecimal.valueOf(props.ranking().defaultHourlyRate());
        }
        int n = rates.size();
        return n % 2 == 1 ? rates.get(n / 2)
                : rates.get(n / 2 - 1).add(rates.get(n / 2)).divide(BigDecimal.valueOf(2));
    }

    private CostEstimateDto calculate(DeviceModel model, RepairCategory category, Long partId, BigDecimal rate,
                                      String rateSource) {
        RepairCategory cat = category == null ? RepairCategory.GENERAL_INSPECTION : category;
        CompatiblePartDto part = null;
        if (cat.isPartBased()) {
            if (partId != null) {
                part = parts.fitment(model.getId(), partId)
                        .orElseThrow(() -> ApiException.badRequest("That part is not compatible with " + model.displayName()));
            } else {
                part = parts.compatibleParts(model.getId(), cat).stream()
                        .filter(CompatiblePartDto::inStock)
                        .min(Comparator.comparing(c -> c.part().price())).orElse(null);
            }
        }
        Estimate e = estimator.estimate(new CostEstimator.Input(model.getCategory(), cat,
                part == null ? null : part.part().price(), part == null ? null : part.part().name(), rate, rateSource));
        return new CostEstimateDto(cat, cat.getLabel(), part == null ? null : part.part().id(),
                part == null ? null : part.part().name(), e.partsCost(), e.labourCost(), e.additionalCost(), e.total(),
                e.low(), e.high(), e.labourHours(),
                e.lines().stream().map(l -> new CostLineDto(l.code(), l.label(), l.amount(), l.basis())).toList(),
                rateSource);
    }
}
