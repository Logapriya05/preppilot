package com.preppilot.candidate.infrastructure;

import com.preppilot.candidate.domain.CandidateProfile;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CandidateProfileRepository extends JpaRepository<CandidateProfile, UUID> {}
