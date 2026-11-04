
package com.repairloop.service;

import com.repairloop.entity.RepairRequest;
import com.repairloop.entity.RepairStatusHistory;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.repository.RepairStatusHistoryRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RepairStatusHistoryService {

    private final RepairRequestRepository repairRequestRepository;
    private final RepairStatusHistoryRepository repairStatusHistoryRepository;

    public RepairStatusHistoryService(
            RepairRequestRepository repairRequestRepository,
            RepairStatusHistoryRepository repairStatusHistoryRepository) {

        this.repairRequestRepository = repairRequestRepository;
        this.repairStatusHistoryRepository = repairStatusHistoryRepository;
    }

    // Customers can access history only for their own repair requests
    @Transactional(readOnly = true)
    public List<RepairStatusHistory> getHistoryForCustomer(
            Long repairId, Long customerId) {

        RepairRequest repair = repairRequestRepository.findById(repairId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Repair request not found."));

        if (!repair.getUserId().equals(customerId)) {
            throw new SecurityException(
                    "You can only view history for your own repairs.");
        }

        return repairStatusHistoryRepository
                .findByRepairIdOrderByChangedAtAsc(repairId);
    }

    // Staff can access history for any repair
    @Transactional(readOnly = true)
    public List<RepairStatusHistory> getHistoryForStaff(Long repairId) {

        if (!repairRequestRepository.existsById(repairId)) {
            throw new IllegalArgumentException(
                    "Repair request not found.");
        }

        return repairStatusHistoryRepository
                .findByRepairIdOrderByChangedAtAsc(repairId);
    }
}
