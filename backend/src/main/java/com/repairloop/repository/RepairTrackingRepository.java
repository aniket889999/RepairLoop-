package com.repairloop.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.repairloop.domain.RepairTracking;

public interface RepairTrackingRepository extends JpaRepository<RepairTracking, Long> {
    @EntityGraph(attributePaths = "changedBy")
    List<RepairTracking> findByRepairRequestIdOrderByCreatedAtAscIdAsc(Long repairRequestId);
}
