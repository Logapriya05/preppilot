package com.preppilot.candidate.infrastructure;

import com.preppilot.candidate.domain.CandidatePreferences;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CandidatePreferencesRepository extends JpaRepository<CandidatePreferences, UUID> {}
