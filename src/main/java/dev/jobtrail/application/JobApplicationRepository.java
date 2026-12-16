package dev.jobtrail.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {
    Page<JobApplication> findByOwnerId(Long ownerId, Pageable pageable);
    Page<JobApplication> findByOwnerIdAndStatus(Long ownerId, Status status, Pageable pageable);
    Optional<JobApplication> findByIdAndOwnerId(Long id, Long ownerId);
    long deleteByOwnerId(Long ownerId);
}
