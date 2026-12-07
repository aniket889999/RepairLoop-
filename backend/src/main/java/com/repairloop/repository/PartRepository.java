package com.repairloop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.Part;
import com.repairloop.domain.RepairCategory;

public interface PartRepository extends JpaRepository<Part, Long> {

    List<Part> findByDeviceCategory(DeviceCategory deviceCategory);

    List<Part> findByDeviceCategoryAndCategory(DeviceCategory deviceCategory, RepairCategory category);

    Optional<Part> findByPartNumber(String partNumber);

    @Query("""
            select p from Part p
            where (:category is null or p.category = :category)
              and (:deviceCategory is null or p.deviceCategory = :deviceCategory)
              and (:q is null or lower(p.name) like lower(concat('%', :q, '%'))
                   or lower(p.partNumber) like lower(concat('%', :q, '%'))
                   or lower(p.brand) like lower(concat('%', :q, '%')))
            order by p.name""")
    List<Part> search(String q, RepairCategory category, DeviceCategory deviceCategory);

    long countByStockLessThan(int stock);
}
