package com.repairloop.service;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.common.ApiException;
import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.DeviceModel;
import com.repairloop.domain.DiagnosisRule;
import com.repairloop.domain.RepairCategory;
import com.repairloop.repository.DeviceModelRepository;
import com.repairloop.repository.DiagnosisRuleRepository;
import com.repairloop.web.dto.CatalogDtos.DeviceModelDto;
import com.repairloop.web.dto.CatalogDtos.DeviceModelUpsert;
import com.repairloop.web.dto.CatalogDtos.DiagnosisRuleDto;
import com.repairloop.web.dto.CatalogDtos.EnumOption;
import com.repairloop.web.dto.CatalogDtos.SymptomDto;

@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final DeviceModelRepository models;
    private final DiagnosisRuleRepository rules;

    public CatalogService(DeviceModelRepository models, DiagnosisRuleRepository rules) {
        this.models = models;
        this.rules = rules;
    }

    public List<EnumOption> deviceCategories() {
        return Arrays.stream(DeviceCategory.values()).map(c -> new EnumOption(c.name(), c.getLabel())).toList();
    }

    public List<EnumOption> repairCategories() {
        return Arrays.stream(RepairCategory.values()).map(c -> new EnumOption(c.name(), c.getLabel())).toList();
    }

    public List<String> brands(DeviceCategory category) {
        return models.findBrandsByCategory(category);
    }

    public List<DeviceModelDto> models(DeviceCategory category, String brand) {
        List<DeviceModel> list;
        if (category == null) {
            list = models.findAllByOrderByCategoryAscBrandAscModelNameAsc();
        } else if (brand == null || brand.isBlank()) {
            list = models.findByCategoryOrderByBrandAscModelNameAsc(category);
        } else {
            list = models.findByCategoryAndBrandIgnoreCaseOrderByModelName(category, brand);
        }
        return list.stream().map(DtoMapper::model).toList();
    }

    public DeviceModelDto model(Long id) {
        return DtoMapper.model(find(id));
    }

    public DeviceModel find(Long id) {
        return models.findById(id).orElseThrow(() -> ApiException.notFound("Device model", id));
    }

    /** Distinct symptoms applicable to a device category, in a stable order. */
    public List<SymptomDto> symptoms(DeviceCategory category) {
        Map<String, String> distinct = new LinkedHashMap<>();
        rules.findApplicable(category).stream()
                .sorted((a, b) -> Boolean.compare(a.getDeviceCategory() == null, b.getDeviceCategory() == null))
                .forEach(r -> distinct.putIfAbsent(r.getSymptomCode(), r.getSymptomLabel()));
        return distinct.entrySet().stream().map(e -> new SymptomDto(e.getKey(), e.getValue())).toList();
    }

    // ---------- admin ----------

    @Transactional
    public DeviceModelDto saveModel(Long id, DeviceModelUpsert in) {
        DeviceModel m = id == null ? new DeviceModel() : find(id);
        m.setCategory(in.category());
        m.setBrand(in.brand().trim());
        m.setModelName(in.modelName().trim());
        m.setReleaseYear(in.releaseYear());
        m.setReplacementCost(in.replacementCost());
        m.setSpecs(in.specs() == null ? new HashMap<>() : new HashMap<>(in.specs()));
        return DtoMapper.model(models.save(m));
    }

    @Transactional
    public void deleteModel(Long id) {
        models.delete(find(id));
    }

    public List<DiagnosisRuleDto> rules() {
        return rules.findAllByOrderBySymptomCodeAscWeightDesc().stream().map(DtoMapper::rule).toList();
    }

    @Transactional
    public DiagnosisRuleDto saveRule(Long id, DiagnosisRuleDto in) {
        DiagnosisRule r = id == null ? new DiagnosisRule()
                : rules.findById(id).orElseThrow(() -> ApiException.notFound("Diagnosis rule", id));
        r.setDeviceCategory(in.deviceCategory());
        r.setSymptomCode(in.symptomCode());
        r.setSymptomLabel(in.symptomLabel());
        r.setRepairCategory(in.repairCategory());
        r.setWeight(in.weight());
        r.setKeywords(in.keywords() == null ? null : in.keywords().toLowerCase(java.util.Locale.ROOT));
        return DtoMapper.rule(rules.save(r));
    }

    @Transactional
    public void deleteRule(Long id) {
        rules.deleteById(id);
    }
}
