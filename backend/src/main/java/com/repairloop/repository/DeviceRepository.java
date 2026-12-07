package com.repairloop.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.repairloop.domain.Device;

public interface DeviceRepository extends JpaRepository<Device, Long> {
    @EntityGraph(attributePaths = "deviceModel")
    List<Device> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);
}
