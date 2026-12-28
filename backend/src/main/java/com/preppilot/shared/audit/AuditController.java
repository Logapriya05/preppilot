package com.preppilot.shared.audit;

import com.preppilot.shared.api.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/audit")
class AuditController {
    record AuditResponse(Instant at, AuditAction action, String subject, UUID actorId) {}

    private final AuditEventRepository events;

    AuditController(AuditEventRepository events) {
        this.events = events;
    }

    /** The newest first. */
    @GetMapping
    PageResponse<AuditResponse> events(@RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(events.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(page, size)),
                event -> new AuditResponse(event.getCreatedAt(), event.getAction(), event.getSubject(), event.getActorId()));
    }
}
