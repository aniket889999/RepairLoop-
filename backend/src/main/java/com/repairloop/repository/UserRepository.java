package com.repairloop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.repairloop.domain.Role;
import com.repairloop.domain.User;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<User> findByRole(Role role);
    long countByRole(Role role);

    /** Token version of an enabled account; empty if the user is gone or disabled. Used on every request. */
    @Query("select u.tokenVersion from User u where u.id = :id and u.enabled = true")
    Optional<Integer> findActiveTokenVersion(Long id);
}
