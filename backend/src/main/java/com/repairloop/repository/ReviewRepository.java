package com.repairloop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.repairloop.domain.Review;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    Optional<Review> findByRepairRequestId(Long repairRequestId);

    @EntityGraph(attributePaths = "customer")
    List<Review> findByTechnicianIdOrderByCreatedAtDesc(Long technicianId);

    List<Review> findByTechnicianId(Long technicianId);
}
