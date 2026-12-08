package com.repairloop.service;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.common.ApiException;
import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.RepairRequest;
import com.repairloop.repository.DiagnosisRuleRepository;
import com.repairloop.service.engine.DiagnosisEngine;
import com.repairloop.service.engine.DiagnosisEngine.Finding;
import com.repairloop.web.dto.CatalogDtos.DiagnosisFindingDto;
import com.repairloop.web.dto.CatalogDtos.DiagnosisPreviewRequest;

@Service
@Transactional(readOnly = true)
public class DiagnosisService {

    private final DiagnosisRuleRepository rules;
    private final CatalogService catalog;
    private final DiagnosisEngine engine = new DiagnosisEngine();

    public DiagnosisService(DiagnosisRuleRepository rules, CatalogService catalog) {
        this.rules = rules;
        this.catalog = catalog;
    }

    public List<DiagnosisFindingDto> preview(DiagnosisPreviewRequest req) {
        DeviceCategory category = req.deviceModelId() != null ? catalog.find(req.deviceModelId()).getCategory()
                : req.category();
        if (category == null) {
            throw ApiException.badRequest("Provide deviceModelId or category");
        }
        return DtoMapper.findings(run(category, req.symptoms(), req.description()));
    }

    public List<Finding> diagnose(RepairRequest request) {
        return run(request.getDevice().getDeviceModel().getCategory(), request.getSymptoms(),
                request.getDescription());
    }

    public List<Finding> run(DeviceCategory category, Set<String> symptoms, String description) {
        return engine.diagnose(rules.findApplicable(category), symptoms == null ? Set.of() : symptoms, description);
    }
}
