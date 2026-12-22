package com.preppilot.performance.infrastructure;

import com.preppilot.performance.domain.QuestionAttempt;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionAttemptRepository extends JpaRepository<QuestionAttempt, UUID> {
    Optional<QuestionAttempt> findByUserIdAndRequestId(UUID userId, UUID requestId);

    List<QuestionAttempt> findByUserIdOrderByAttemptedAtAscIdAsc(UUID userId);

    List<QuestionAttempt> findByUserIdAndQuestionIdOrderByAttemptedAtDescIdDesc(UUID userId, String questionId);

    Page<QuestionAttempt> findByUserIdOrderByAttemptedAtDescIdDesc(UUID userId, Pageable page);
}
