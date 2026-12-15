package dev.jobtrail.resume;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ResumeRepository extends JpaRepository<Resume, Long> {
    Optional<Resume> findByOwnerId(Long ownerId);
    long deleteByOwnerId(Long ownerId);
}
