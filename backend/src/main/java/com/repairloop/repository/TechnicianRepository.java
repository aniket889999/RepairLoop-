package com.repairloop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.repairloop.domain.Technician;

public interface TechnicianRepository extends JpaRepository<Technician, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<Technician> findByUserId(Long userId);

    @EntityGraph(attributePaths = "user")
    @Query("select t from Technician t where t.user.enabled = true")
    List<Technician> findAllActive();

    @EntityGraph(attributePaths = "user")
    List<Technician> findAllByOrderByIdAsc();
}
