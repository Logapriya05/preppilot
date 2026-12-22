package com.preppilot.assessment.infrastructure;

import com.preppilot.assessment.domain.Assessment;
import com.preppilot.assessment.domain.AssessmentStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AssessmentRepository extends JpaRepository<Assessment, UUID> {
    Optional<Assessment> findByUserIdAndRequestId(UUID userId, UUID requestId);

    List<Assessment> findTop50ByUserIdOrderByStartedAtDesc(UUID userId);

    Optional<Assessment> findByUserIdAndStatus(UUID userId, AssessmentStatus status);

    /** Waits for another request on the same test to finish, so a test is closed only once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Assessment a where a.id = :id and a.userId = :userId")
    Optional<Assessment> lock(UUID id, UUID userId);
}
