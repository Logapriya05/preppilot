package com.preppilot.planning.api;

import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.planning.domain.PlanVersion;
import com.preppilot.planning.domain.TaskStatus;
import com.preppilot.planning.domain.Trigger;
import com.preppilot.planning.domain.VersionStatus;
import com.preppilot.scheduler.model.Feasibility;
import com.preppilot.scheduler.model.Finding;
import com.preppilot.scheduler.model.ReasonCode;
import com.preppilot.scheduler.model.Schedule;
import com.preppilot.scheduler.model.TaskType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PlanResponses {
    private PlanResponses() {}

    public record FeasibilityResponse(Feasibility feasibility, List<Finding> findings, long availableMinutes,
            long requiredMinutes, long wantedMinutes, long plannedMinutes, int questions, String algorithmVersion) {
        static FeasibilityResponse from(Schedule schedule) {
            int questions = (int) schedule.tasks().stream().filter(task -> task.type() == TaskType.PRACTICE).count();
            return new FeasibilityResponse(schedule.feasibility(), schedule.findings(), schedule.availableMinutes(),
                    schedule.requiredMinutes(), schedule.wantedMinutes(), schedule.plannedMinutes(), questions,
                    schedule.algorithmVersion());
        }
    }

    public record VersionResponse(int number, VersionStatus status, Trigger trigger, Feasibility feasibility,
            List<Finding> findings, LocalDate startsOn, LocalDate endsOn, long availableMinutes, long plannedMinutes,
            String algorithmVersion, Instant createdAt) {
        static VersionResponse from(PlanVersion version) {
            return new VersionResponse(version.getVersionNumber(), version.getStatus(), version.getTrigger(),
                    version.getFeasibility(), version.getFindings(), version.getStartsOn(), version.getEndsOn(),
                    version.getAvailableMinutes(), version.getPlannedMinutes(), version.getAlgorithmVersion(),
                    version.getCreatedAt());
        }
    }

    /** today is the current date in the plan's time zone, so the client never has to work it out. */
    public record PlanResponse(UUID id, String targetRole, String timezone, LocalDate today, VersionResponse version) {}

    public record TaskResponse(UUID id, LocalDate date, int sequence, TaskType type, String topicId, String topicName,
            String questionId, String questionTitle, Difficulty difficulty, int estimatedMinutes, TaskStatus status,
            boolean pinned, List<ReasonCode> reasons, Map<String, Double> score) {}
}
