package demo;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TaskStore {
    private final Map<UUID, Task> tasks = new LinkedHashMap<>();
    private static final int MAX_TASKS = 500;

    public static final class MissingTask extends RuntimeException { }
    public static final class Conflict extends RuntimeException {
        public Conflict(String message) { super(message); }
    }

    public synchronized Task create(String title, Task.Priority priority, int estimate) {
        if (tasks.size() >= MAX_TASKS) throw new Conflict("Demo storage limit reached");
        Task task = new Task(UUID.randomUUID(), title, priority, Task.Status.TODO, estimate, null);
        tasks.put(task.id(), task);
        return task;
    }

    public synchronized List<Task> list(Task.Status status) {
        return tasks.values().stream().filter(t -> status == null || t.status() == status).toList();
    }

    public synchronized Task get(UUID id) {
        Task task = tasks.get(id);
        if (task == null) throw new MissingTask();
        return task;
    }

    public synchronized Task update(UUID id, String title, Task.Priority priority, int estimate) {
        Task old = get(id);
        Task task = new Task(id, title, priority, old.status(), estimate, old.completedAt());
        tasks.put(id, task);
        return task;
    }

    public synchronized Task complete(UUID id) {
        Task old = get(id);
        if (old.status() == Task.Status.COMPLETED) throw new Conflict("Task already completed");
        Task task = new Task(id, old.title(), old.priority(), Task.Status.COMPLETED,
                old.estimateMinutes(), Instant.now());
        tasks.put(id, task);
        return task;
    }

    public synchronized void delete(UUID id) {
        get(id);
        tasks.remove(id);
    }
}
