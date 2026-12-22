package com.preppilot.adaptation.infrastructure;

import com.preppilot.adaptation.domain.Proposal;
import com.preppilot.adaptation.domain.ProposalStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProposalRepository extends JpaRepository<Proposal, UUID> {
    Optional<Proposal> findByPlanIdAndRequestId(UUID planId, UUID requestId);

    Optional<Proposal> findByIdAndPlanIdAndUserId(UUID id, UUID planId, UUID userId);

    List<Proposal> findByPlanIdAndStatusOrderByDecidedAtDesc(UUID planId, ProposalStatus status);

    Optional<Proposal> findFirstBySourceVersionIdAndStatusOrderByDecidedAtDesc(
            UUID sourceVersionId, ProposalStatus status);
}
