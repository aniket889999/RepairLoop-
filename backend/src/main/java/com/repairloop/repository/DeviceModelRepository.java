package com.repairloop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.DeviceModel;

public interface DeviceModelRepository extends JpaRepository<DeviceModel, Long> {

    @Query("select distinct m.brand from DeviceModel m where m.category = :category order by m.brand")
    List<String> findBrandsByCategory(DeviceCategory category);

    List<DeviceModel> findByCategoryAndBrandIgnoreCaseOrderByModelName(DeviceCategory category, String brand);

    List<DeviceModel> findByCategoryOrderByBrandAscModelNameAsc(DeviceCategory category);

    List<DeviceModel> findAllByOrderByCategoryAscBrandAscModelNameAsc();

    Optional<DeviceModel> findByBrandIgnoreCaseAndModelNameIgnoreCase(String brand, String modelName);
}
