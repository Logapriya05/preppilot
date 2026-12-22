package com.preppilot.revision.application;

import java.util.UUID;

/** Published inside the transaction that saved a review result. */
public record RecallRecorded(UUID userId, String questionId) {}
