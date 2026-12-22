package com.preppilot.shared.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** publicUrl is the address people open in their browser, without a trailing slash. */
@Validated
@ConfigurationProperties("preppilot")
public record PrepPilotProperties(@NotBlank String publicUrl, @NotBlank String mailFrom) {}
