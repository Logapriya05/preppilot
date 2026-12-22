package com.preppilot.candidate.infrastructure;

import com.preppilot.candidate.domain.AvailabilityException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AvailabilityExceptionRepository extends JpaRepository<AvailabilityException, UUID> {
    List<AvailabilityException> findByUserIdOrderByDate(UUID userId);

    boolean existsByUserIdAndDate(UUID userId, LocalDate date);

    int countByUserId(UUID userId);

    @Modifying
    @Query("delete from AvailabilityException e where e.id = :id and e.userId = :userId")
    int deleteOwned(UUID id, UUID userId);
}
