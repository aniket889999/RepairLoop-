package com.repairloop.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.domain.DeviceModel;
import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairStatus;
import com.repairloop.domain.Role;
import com.repairloop.repository.CompatibilityRepository;
import com.repairloop.repository.DeviceModelRepository;
import com.repairloop.repository.DeviceRepository;
import com.repairloop.repository.PartRepository;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.repository.UserRepository;
import com.repairloop.web.dto.AdminDtos.StatsDto;

/** Module 7: platform statistics, including the environmental impact of completed repairs. */
@Service
@Transactional(readOnly = true)
public class StatsService {

    static final int LOW_STOCK = 3;

    private final UserRepository users;
    private final DeviceRepository devices;
    private final DeviceModelRepository models;
    private final PartRepository parts;
    private final CompatibilityRepository compatibility;
    private final RepairRequestRepository repairs;

    public StatsService(UserRepository users, DeviceRepository devices, DeviceModelRepository models,
                        PartRepository parts, CompatibilityRepository compatibility, RepairRequestRepository repairs) {
        this.users = users;
        this.devices = devices;
        this.models = models;
        this.parts = parts;
        this.compatibility = compatibility;
        this.repairs = repairs;
    }

    public StatsDto stats() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (RepairStatus s : RepairStatus.values()) {
            byStatus.put(s.name(), 0L);
        }
        repairs.countGroupedByStatus().forEach(row -> byStatus.put(row[0].toString(), (Long) row[1]));
        Map<String, Long> byCategory = new LinkedHashMap<>();
        repairs.countGroupedByCategory().forEach(row -> byCategory.put(row[0].toString(), (Long) row[1]));

        BigDecimal savings = BigDecimal.ZERO;
        double ewaste = 0;
        double co2 = 0;
        var completed = repairs.findByStatus(RepairStatus.COMPLETED);
        for (RepairRequest r : completed) {
            DeviceModel m = r.getDevice().getDeviceModel();
            if (r.getAcceptedEstimate() != null) {
                BigDecimal s = m.getReplacementCost().subtract(r.getAcceptedEstimate().getTotalCost());
                if (s.signum() > 0) {
                    savings = savings.add(s);
                }
            }
            ewaste += m.getCategory().getWeightKg();
            co2 += m.getCategory().getManufacturingCo2Kg();
        }
        BigDecimal avg = repairs.averageAcceptedCost();
        return new StatsDto(users.count(), users.countByRole(Role.CUSTOMER), users.countByRole(Role.TECHNICIAN),
                devices.count(), models.count(), parts.count(), compatibility.count(),
                parts.countByStockLessThan(LOW_STOCK), repairs.count(), completed.size(), byStatus, byCategory,
                avg == null ? BigDecimal.ZERO : avg.setScale(2, RoundingMode.HALF_UP), savings,
                Math.round(ewaste * 10) / 10.0, Math.round(co2));
    }
}
