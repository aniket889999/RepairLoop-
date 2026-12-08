package com.repairloop.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.repairloop.domain.DiagnosisResult;

public interface DiagnosisResultRepository extends JpaRepository<DiagnosisResult, Long> {

    List<DiagnosisResult> findByRepairRequestIdOrderByRankNo(Long repairRequestId);
}
