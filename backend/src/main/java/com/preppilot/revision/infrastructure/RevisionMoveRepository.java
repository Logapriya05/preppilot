package com.preppilot.revision.infrastructure;

import com.preppilot.revision.domain.RevisionMove;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevisionMoveRepository extends JpaRepository<RevisionMove, UUID> {}
