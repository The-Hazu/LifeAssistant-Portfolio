package demo;

import java.time.Instant;
import java.util.UUID;

public record Task(UUID id, String title, Priority priority, Status status,
                   int estimateMinutes, Instant completedAt) {
    public enum Priority { LOW, MEDIUM, HIGH }
    public enum Status { TODO, COMPLETED }

    public Task {
        if (id == null || priority == null || status == null) {
            throw new IllegalArgumentException("Required task field missing");
        }
        if (title == null || title.isBlank() || title.strip().length() > 200) {
            throw new IllegalArgumentException("Title must contain 1 to 200 characters");
        }
        title = title.strip();
        if (estimateMinutes < 1 || estimateMinutes > 1440) {
            throw new IllegalArgumentException("Estimate must be 1 to 1440 minutes");
        }
        if ((status == Status.COMPLETED) != (completedAt != null)) {
            throw new IllegalArgumentException("Completion time does not match status");
        }
    }
}
