package com.repairloop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.repairloop.domain.Compatibility;

public interface CompatibilityRepository extends JpaRepository<Compatibility, Long> {

    @EntityGraph(attributePaths = {"part", "deviceModel"})
    List<Compatibility> findByDeviceModelId(Long deviceModelId);

    @EntityGraph(attributePaths = {"part", "deviceModel"})
    List<Compatibility> findByPartId(Long partId);

    @EntityGraph(attributePaths = {"part", "deviceModel"})
    List<Compatibility> findAllByOrderByIdDesc();

    Optional<Compatibility> findByDeviceModelIdAndPartId(Long deviceModelId, Long partId);
}
