package com.preppilot.performance.infrastructure;

import com.preppilot.performance.domain.MasterySnapshot;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MasterySnapshotRepository extends JpaRepository<MasterySnapshot, UUID> {
    List<MasterySnapshot> findByUserIdAndTopicIdOrderByCalculatedAtAsc(UUID userId, String topicId);
}
