package com.repairloop.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.repairloop.domain.EstimateStatus;
import com.repairloop.domain.RepairEstimate;

public interface RepairEstimateRepository extends JpaRepository<RepairEstimate, Long> {

    @EntityGraph(attributePaths = {"technician", "technician.user", "part"})
    List<RepairEstimate> findByRepairRequestIdOrderByTotalCostAsc(Long repairRequestId);

    @EntityGraph(attributePaths = {"repairRequest", "repairRequest.device", "repairRequest.device.deviceModel"})
    List<RepairEstimate> findByTechnicianIdOrderByCreatedAtDesc(Long technicianId);

    boolean existsByRepairRequestIdAndTechnicianId(Long repairRequestId, Long technicianId);

    long countByRepairRequestIdAndStatus(Long repairRequestId, EstimateStatus status);

    @EntityGraph(attributePaths = {"repairRequest", "technician", "technician.user"})
    List<RepairEstimate> findByStatusAndValidUntilBefore(EstimateStatus status, LocalDateTime time);
}
