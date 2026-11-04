
package com.repairloop.service;

import com.repairloop.entity.RepairRequest;
import com.repairloop.entity.RepairStatusHistory;
import com.repairloop.entity.User;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.repository.RepairStatusHistoryRepository;
import com.repairloop.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class RepairRequestService {

    private final RepairRequestRepository repairRequestRepository;
    private final UserRepository userRepository;
    private final RepairStatusHistoryRepository repairStatusHistoryRepository;

    public RepairRequestService(
            RepairRequestRepository repairRequestRepository,
            UserRepository userRepository,
            RepairStatusHistoryRepository repairStatusHistoryRepository) {

        this.repairRequestRepository = repairRequestRepository;
        this.userRepository = userRepository;
        this.repairStatusHistoryRepository = repairStatusHistoryRepository;
    }

    // Create a new repair request
    @Transactional
    public RepairRequest createRepairRequest(RepairRequest request) {

        if (!userRepository.existsById(request.getUserId())) {
            throw new IllegalArgumentException(
                    "User not found. Please register or log in first.");
        }

        request.setId(null);
        request.setStatus("SUBMITTED");
        request.setTechnicianId(null);
        request.setEstimatedCost(null);
        request.setEstimatedCompletionDate(null);

        RepairRequest savedRequest =
                repairRequestRepository.save(request);

        // Record the initial status
        recordStatusHistory(
                savedRequest.getId(),
                null,
                "SUBMITTED",
                savedRequest.getUserId());

        return savedRequest;
    }

    // Get repair requests belonging to a particular user
    @Transactional(readOnly = true)
    public List<RepairRequest> getRequestsByUserId(Long userId) {

        if (!userRepository.existsById(userId)) {
            throw new IllegalArgumentException("User not found.");
        }

        return repairRequestRepository.findByUserId(userId);
    }

    // Get all repair requests for authorized staff
    @Transactional(readOnly = true)
    public List<RepairRequest> getAllRepairRequests() {
        return repairRequestRepository.findAll();
    }

    // Get registered technician accounts
    @Transactional(readOnly = true)
    public List<User> getAllTechnicians() {

        return userRepository.findByRoleIgnoreCase("TECHNICIAN")
                .stream()
                .map(user -> {
                    User technician = new User();
                    technician.setId(user.getId());
                    technician.setFullName(user.getFullName());
                    technician.setEmail(user.getEmail());
                    technician.setRole(user.getRole());
                    return technician;
                })
                .toList();
    }

    // Assign a registered technician to a repair request
    @Transactional
    public RepairRequest assignTechnician(
            Long repairId, Long technicianId) {

        if (technicianId == null) {
            throw new IllegalArgumentException(
                    "Please select a technician.");
        }

        RepairRequest request = repairRequestRepository.findById(repairId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Repair request not found."));

        User technician = userRepository.findById(technicianId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Technician account not found."));

        if (!"TECHNICIAN".equalsIgnoreCase(technician.getRole())) {
            throw new IllegalArgumentException(
                    "The selected user is not a registered technician.");
        }

        request.setTechnicianId(technician.getId());

        return repairRequestRepository.save(request);
    }

    // Update repair cost and expected completion date
    @Transactional
    public RepairRequest updateRepairEstimate(
            Long repairId,
            BigDecimal estimatedCost,
            LocalDate estimatedCompletionDate) {

        if (estimatedCost == null
                || estimatedCost.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Estimated cost must be zero or greater.");
        }

        if (estimatedCompletionDate == null) {
            throw new IllegalArgumentException(
                    "Expected completion date is required.");
        }

        if (estimatedCompletionDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Expected completion date cannot be in the past.");
        }

        RepairRequest request = repairRequestRepository.findById(repairId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Repair request not found."));

        request.setEstimatedCost(estimatedCost);
        request.setEstimatedCompletionDate(estimatedCompletionDate);

        return repairRequestRepository.save(request);
    }

    // Update repair status and record the staff member responsible
    @Transactional
    public RepairRequest updateRepairStatus(
            Long repairId,
            String newStatus,
            Long staffUserId) {

        if (newStatus == null
                || (!"DIAGNOSING".equals(newStatus)
                && !"IN_PROGRESS".equals(newStatus)
                && !"COMPLETED".equals(newStatus))) {

            throw new IllegalArgumentException(
                    "Status must be DIAGNOSING, IN_PROGRESS, or COMPLETED.");
        }

        if (staffUserId == null
                || !userRepository.existsById(staffUserId)) {
            throw new IllegalArgumentException(
                    "Authenticated staff account was not found.");
        }

        RepairRequest request = repairRequestRepository.findById(repairId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Repair request not found."));

        String previousStatus = request.getStatus();

        if ("COMPLETED".equals(previousStatus)) {
            throw new IllegalArgumentException(
                    "A completed repair cannot be updated.");
        }

        // Avoid duplicate history entries for unchanged status
        if (newStatus.equals(previousStatus)) {
            return request;
        }

        request.setStatus(newStatus);

        RepairRequest savedRequest =
                repairRequestRepository.save(request);

        // Record the successful transition and staff member
        recordStatusHistory(
                savedRequest.getId(),
                previousStatus,
                newStatus,
                staffUserId);

        return savedRequest;
    }

    // Save status history with the associated user's details
    private void recordStatusHistory(
            Long repairId,
            String previousStatus,
            String newStatus,
            Long userId) {

        RepairStatusHistory history = new RepairStatusHistory();

        history.setRepairId(repairId);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setChangedByUserId(userId);

        if (userId != null) {
            userRepository.findById(userId).ifPresent(user ->
                    history.setChangedByName(user.getFullName()));
        }

        repairStatusHistoryRepository.save(history);
    }
}
