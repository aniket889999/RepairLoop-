package com.repairloop.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.repairloop.domain.RepairEstimate;

public interface RepairEstimateRepository extends JpaRepository<RepairEstimate, Long> {

    @EntityGraph(attributePaths = {"technician", "technician.user", "part"})
    List<RepairEstimate> findByRepairRequestIdOrderByCreatedAtAsc(Long repairRequestId);

    @EntityGraph(attributePaths = {"repairRequest", "repairRequest.device", "repairRequest.device.deviceModel"})
    List<RepairEstimate> findByTechnicianIdOrderByCreatedAtDesc(Long technicianId);

    boolean existsByRepairRequestIdAndTechnicianId(Long repairRequestId, Long technicianId);

}
