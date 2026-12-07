package com.repairloop.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import com.repairloop.domain.Role;

public final class AdminDtos {

    private AdminDtos() {
    }

    public record StatsDto(long totalUsers, long customers, long technicians, long devices, long deviceModels,
                           long parts, long compatibilityRecords, long lowStockParts, long totalRepairs,
                           long completedRepairs, Map<String, Long> repairsByStatus,
                           Map<String, Long> repairsByCategory, BigDecimal averageRepairCost,
                           BigDecimal estimatedCustomerSavings, double ewasteAvoidedKg, double co2AvoidedKg) {
    }

    public record UserAdminUpdate(Boolean enabled, Role role) {
    }

    public record NotificationDto(Long id, String title, String message, String link, boolean read,
                                  LocalDateTime createdAt) {
    }
}
