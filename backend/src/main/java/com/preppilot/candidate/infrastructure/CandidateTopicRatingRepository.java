package com.preppilot.candidate.infrastructure;

import com.preppilot.candidate.domain.CandidateTopicRating;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CandidateTopicRatingRepository extends JpaRepository<CandidateTopicRating, CandidateTopicRating.Id> {
    List<CandidateTopicRating> findByIdUserId(UUID userId);

    @Modifying
    @Query("delete from CandidateTopicRating r where r.id.userId = :userId")
    void deleteAllFor(UUID userId);
}
