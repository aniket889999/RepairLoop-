package com.repairloop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.repairloop.domain.AssignmentStatus;
import com.repairloop.domain.TechnicianAssignment;

public interface TechnicianAssignmentRepository extends JpaRepository<TechnicianAssignment, Long> {

    @EntityGraph(attributePaths = {"technician", "technician.user", "assignedBy"})
    List<TechnicianAssignment> findByRepairRequestIdOrderByCreatedAtAscIdAsc(Long repairRequestId);

    Optional<TechnicianAssignment> findFirstByRepairRequestIdAndStatus(Long repairRequestId, AssignmentStatus status);

    boolean existsByRepairRequestIdAndTechnicianIdAndStatusIn(Long repairRequestId, Long technicianId,
                                                              java.util.Collection<AssignmentStatus> statuses);
}
