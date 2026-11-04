
package com.repairloop.repository;

import com.repairloop.entity.RepairStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RepairStatusHistoryRepository
        extends JpaRepository<RepairStatusHistory, Long> {

    List<RepairStatusHistory> findByRepairIdOrderByChangedAtAsc(
            Long repairId);
}
