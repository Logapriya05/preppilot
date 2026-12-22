package com.preppilot.revision.infrastructure;

import com.preppilot.revision.domain.RevisionItem;
import com.preppilot.revision.domain.RevisionStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevisionItemRepository extends JpaRepository<RevisionItem, UUID> {
    List<RevisionItem> findByUserIdAndStatusOrderByDueOnAscQuestionIdAsc(UUID userId, RevisionStatus status);

    List<RevisionItem> findByUserIdAndStatusOrderByClosedAtDescIdDesc(UUID userId, RevisionStatus status);

    Optional<RevisionItem> findByUserIdAndQuestionIdAndStatus(UUID userId, String questionId, RevisionStatus status);

    Optional<RevisionItem> findByIdAndUserId(UUID id, UUID userId);
}
