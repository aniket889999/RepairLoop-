package com.repairloop.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.common.ApiException;
import com.repairloop.domain.Device;
import com.repairloop.domain.RepairStatus;
import com.repairloop.repository.DeviceRepository;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.repository.UserRepository;
import com.repairloop.web.dto.CatalogDtos.DeviceCreate;
import com.repairloop.web.dto.CatalogDtos.DeviceDto;

@Service
@Transactional(readOnly = true)
public class DeviceService {

    private final DeviceRepository devices;
    private final UserRepository users;
    private final CatalogService catalog;
    private final RepairRequestRepository repairs;

    public DeviceService(DeviceRepository devices, UserRepository users, CatalogService catalog,
                         RepairRequestRepository repairs) {
        this.devices = devices;
        this.users = users;
        this.catalog = catalog;
        this.repairs = repairs;
    }

    public List<DeviceDto> mine(Long userId) {
        return devices.findByOwnerIdOrderByCreatedAtDesc(userId).stream().map(DtoMapper::device).toList();
    }

    @Transactional
    public DeviceDto add(Long userId, DeviceCreate in) {
        Device d = new Device();
        d.setOwner(users.getReferenceById(userId));
        d.setDeviceModel(catalog.find(in.deviceModelId()));
        d.setNickname(in.nickname());
        d.setSerialNumber(in.serialNumber());
        d.setPurchaseYear(in.purchaseYear());
        return DtoMapper.device(devices.save(d));
    }

    @Transactional
    public void delete(Long userId, Long deviceId) {
        Device d = owned(userId, deviceId);
        if (repairs.existsByDeviceIdAndStatusIn(deviceId, java.util.EnumSet.allOf(RepairStatus.class))) {
            throw ApiException.conflict("This device has repair history and cannot be removed");
        }
        devices.delete(d);
    }

    public Device owned(Long userId, Long deviceId) {
        Device d = devices.findById(deviceId).orElseThrow(() -> ApiException.notFound("Device", deviceId));
        if (!d.getOwner().getId().equals(userId)) {
            throw ApiException.forbidden("This device belongs to another user");
        }
        return d;
    }
}
