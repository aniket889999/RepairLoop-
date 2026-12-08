package com.repairloop.repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairStatus;

public interface RepairRequestRepository extends JpaRepository<RepairRequest, Long> {

    @EntityGraph(attributePaths = {"device", "device.deviceModel", "assignedTechnician"})
    List<RepairRequest> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    @EntityGraph(attributePaths = {"device", "device.deviceModel", "customer"})
    List<RepairRequest> findByAssignedTechnicianIdOrderByUpdatedAtDesc(Long technicianId);

    @EntityGraph(attributePaths = {"device", "device.deviceModel", "customer"})
    List<RepairRequest> findByStatusInOrderByCreatedAtDesc(Collection<RepairStatus> statuses);

    @EntityGraph(attributePaths = {"device", "device.deviceModel", "customer", "assignedTechnician"})
    List<RepairRequest> findAllByOrderByCreatedAtDesc();

    long countByAssignedTechnicianIdAndStatusIn(Long technicianId, Collection<RepairStatus> statuses);

    long countByStatus(RepairStatus status);

    @Query("""
            select r.assignedTechnician.id, count(r) from RepairRequest r
            where r.assignedTechnician is not null and r.status in :statuses
            group by r.assignedTechnician.id""")
    List<Object[]> countActiveJobsByTechnician(Collection<RepairStatus> statuses);

    boolean existsByDeviceIdAndStatusIn(Long deviceId, Collection<RepairStatus> statuses);

    @EntityGraph(attributePaths = {"device", "device.deviceModel", "customer", "assignedTechnician"})
    List<RepairRequest> findByStatusAndUpdatedAtBefore(RepairStatus status, java.time.LocalDateTime before);

    @EntityGraph(attributePaths = {"device", "device.deviceModel", "acceptedEstimate"})
    List<RepairRequest> findByStatusIn(Collection<RepairStatus> statuses);

    @Query("select r.status, count(r) from RepairRequest r group by r.status")
    List<Object[]> countGroupedByStatus();

    @Query("select r.primaryCategory, count(r) from RepairRequest r where r.primaryCategory is not null group by r.primaryCategory")
    List<Object[]> countGroupedByCategory();

    @Query("select avg(e.totalCost) from RepairRequest r join r.acceptedEstimate e")
    BigDecimal averageAcceptedCost();

    @EntityGraph(attributePaths = {"device", "device.deviceModel", "acceptedEstimate"})
    List<RepairRequest> findByStatus(RepairStatus status);
}
