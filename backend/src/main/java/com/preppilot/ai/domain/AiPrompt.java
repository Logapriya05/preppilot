package com.preppilot.ai.domain;

/**
 * instructions are ours. data is JSON that may hold text from users, so it must never be mixed into the instructions.
 * schema is the JSON schema the answer must follow.
 */
public record AiPrompt(String instructions, String data, String schema) {}
