package com.repairloop.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.DiagnosisRule;

public interface DiagnosisRuleRepository extends JpaRepository<DiagnosisRule, Long> {

    @Query("select r from DiagnosisRule r where r.deviceCategory is null or r.deviceCategory = :category")
    List<DiagnosisRule> findApplicable(DeviceCategory category);

    List<DiagnosisRule> findAllByOrderBySymptomCodeAscWeightDesc();
}
