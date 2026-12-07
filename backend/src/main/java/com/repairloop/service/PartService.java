package com.repairloop.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.common.ApiException;
import com.repairloop.domain.Compatibility;
import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.DeviceModel;
import com.repairloop.domain.Part;
import com.repairloop.domain.RepairCategory;
import com.repairloop.repository.CompatibilityRepository;
import com.repairloop.repository.DeviceModelRepository;
import com.repairloop.repository.PartRepository;
import com.repairloop.service.engine.CompatibilityMatcher;
import com.repairloop.service.engine.CompatibilityMatcher.Match;
import com.repairloop.web.dto.PartDtos.CompareRequest;
import com.repairloop.web.dto.PartDtos.CompareResponse;
import com.repairloop.web.dto.PartDtos.CompatibilityDto;
import com.repairloop.web.dto.PartDtos.CompatibilityUpsert;
import com.repairloop.web.dto.PartDtos.CompatiblePartDto;
import com.repairloop.web.dto.PartDtos.PartDto;
import com.repairloop.web.dto.PartDtos.PartUpsert;

/** Module 3: compatible spare-parts finder, comparison and parts administration. */
@Service
@Transactional(readOnly = true)
public class PartService {

    private final PartRepository parts;
    private final CompatibilityRepository compatibility;
    private final DeviceModelRepository models;
    private final CompatibilityMatcher matcher = new CompatibilityMatcher();

    public PartService(PartRepository parts, CompatibilityRepository compatibility, DeviceModelRepository models) {
        this.parts = parts;
        this.compatibility = compatibility;
        this.models = models;
    }

    /**
     * Parts compatible with a device model, best match first, then in-stock, then cheapest.
     */
    public List<CompatiblePartDto> compatibleParts(Long deviceModelId, RepairCategory category) {
        DeviceModel model = model(deviceModelId);
        Map<Long, Compatibility> records = compatibility.findByDeviceModelId(deviceModelId).stream()
                .collect(Collectors.toMap(c -> c.getPart().getId(), Function.identity()));
        List<Part> candidates = category == null ? parts.findByDeviceCategory(model.getCategory())
                : parts.findByDeviceCategoryAndCategory(model.getCategory(), category);
        List<CompatiblePartDto> out = new ArrayList<>();
        for (Part p : candidates) {
            Match m = matcher.match(model, p, records.get(p.getId()));
            if (m != null) {
                out.add(new CompatiblePartDto(DtoMapper.part(p), m.type(), m.score(), m.reasons(), p.getStock() > 0));
            }
        }
        out.sort(Comparator.comparingInt(CompatiblePartDto::matchScore).reversed()
                .thenComparing(CompatiblePartDto::inStock, Comparator.reverseOrder())
                .thenComparing(c -> c.part().price()));
        return out;
    }

    /** Cheapest in-stock compatible part for a category, used for cost estimates. */
    public Optional<BigDecimal> cheapestCompatiblePrice(Long deviceModelId, RepairCategory category) {
        return compatibleParts(deviceModelId, category).stream().filter(CompatiblePartDto::inStock)
                .map(c -> c.part().price()).min(Comparator.naturalOrder());
    }

    public Optional<CompatiblePartDto> fitment(Long deviceModelId, Long partId) {
        DeviceModel model = model(deviceModelId);
        Part p = find(partId);
        Compatibility rec = compatibility.findByDeviceModelIdAndPartId(deviceModelId, partId).orElse(null);
        Match m = matcher.match(model, p, rec);
        return Optional.ofNullable(m).map(x -> new CompatiblePartDto(DtoMapper.part(p), x.type(), x.score(),
                x.reasons(), p.getStock() > 0));
    }

    public List<PartDto> search(String q, RepairCategory category, DeviceCategory deviceCategory) {
        String query = q == null || q.isBlank() ? null : q.trim();
        return parts.search(query, category, deviceCategory).stream().map(DtoMapper::part).toList();
    }

    public PartDto get(Long id) {
        return DtoMapper.part(find(id));
    }

    public CompareResponse compare(CompareRequest req) {
        List<Part> list = req.partIds().stream().distinct().map(this::find).toList();
        TreeSet<String> keys = new TreeSet<>();
        list.forEach(p -> p.getSpecs().keySet().stream().filter(k -> !k.startsWith(Part.FIT_PREFIX))
                .forEach(keys::add));
        Long cheapest = list.stream().min(Comparator.comparing(Part::getPrice)).map(Part::getId).orElse(null);
        Long warranty = list.stream().max(Comparator.comparingInt(Part::getWarrantyMonths)).map(Part::getId)
                .orElse(null);
        Map<Long, CompatiblePartDto> fit = new LinkedHashMap<>();
        if (req.deviceModelId() != null) {
            list.forEach(p -> fit.put(p.getId(), fitment(req.deviceModelId(), p.getId()).orElse(null)));
        }
        return new CompareResponse(list.stream().map(DtoMapper::part).toList(), List.copyOf(keys), cheapest,
                warranty, fit);
    }

    public Part find(Long id) {
        return parts.findById(id).orElseThrow(() -> ApiException.notFound("Part", id));
    }

    private DeviceModel model(Long id) {
        return models.findById(id).orElseThrow(() -> ApiException.notFound("Device model", id));
    }

    // ---------- admin ----------

    @Transactional
    public PartDto save(Long id, PartUpsert in) {
        Part p = id == null ? new Part() : find(id);
        p.setName(in.name().trim());
        p.setPartNumber(in.partNumber().trim());
        p.setCategory(in.category());
        p.setDeviceCategory(in.deviceCategory());
        p.setBrand(in.brand());
        p.setQuality(in.quality());
        p.setPrice(in.price());
        p.setStock(in.stock());
        p.setSupplierName(in.supplierName());
        p.setWarrantyMonths(in.warrantyMonths());
        p.setDescription(in.description());
        p.setSpecs(in.specs() == null ? new HashMap<>() : new HashMap<>(in.specs()));
        return DtoMapper.part(parts.save(p));
    }

    @Transactional
    public void delete(Long id) {
        parts.delete(find(id));
    }

    public List<CompatibilityDto> compatibilityRecords(Long deviceModelId) {
        List<Compatibility> list = deviceModelId == null ? compatibility.findAllByOrderByIdDesc()
                : compatibility.findByDeviceModelId(deviceModelId);
        return list.stream().map(DtoMapper::compatibility).toList();
    }

    @Transactional
    public CompatibilityDto saveCompatibility(CompatibilityUpsert in) {
        DeviceModel m = model(in.deviceModelId());
        Part p = find(in.partId());
        if (p.getDeviceCategory() != m.getCategory()) {
            throw ApiException.badRequest("Part is for " + p.getDeviceCategory().getLabel()
                    + " devices but the model is a " + m.getCategory().getLabel());
        }
        Compatibility c = compatibility.findByDeviceModelIdAndPartId(m.getId(), p.getId()).orElseGet(() -> {
            Compatibility n = new Compatibility();
            n.setDeviceModel(m);
            n.setPart(p);
            return n;
        });
        c.setVerified(in.verified());
        c.setNotes(in.notes());
        return DtoMapper.compatibility(compatibility.save(c));
    }

    @Transactional
    public void deleteCompatibility(Long id) {
        compatibility.deleteById(id);
    }

    /** Called when a repair using this part completes: confirms the fitment automatically. */
    @Transactional
    public void confirmFitmentFromRepair(DeviceModel model, Part part) {
        Compatibility c = compatibility.findByDeviceModelIdAndPartId(model.getId(), part.getId()).orElseGet(() -> {
            Compatibility n = new Compatibility();
            n.setDeviceModel(model);
            n.setPart(part);
            n.setNotes("Confirmed automatically by a completed repair");
            return n;
        });
        c.setVerified(true);
        compatibility.save(c);
        if (part.getStock() > 0) {
            part.setStock(part.getStock() - 1);
        }
    }
}
