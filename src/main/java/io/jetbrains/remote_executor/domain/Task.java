package io.jetbrains.remote_executor.domain;

import io.jetbrains.remote_executor.DTOs.TaskResponse;
import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue
    private UUID id;

    @Lob
    @Column(nullable = false)
    private String script;

    @Column(nullable = false)
    private Double cpuRequest;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Lob
    private String outputLog;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant startedAt;

    private Instant finishedAt;

    public enum Status {
        QUEUED,
        IN_PROGRESS,
        FINISHED,
        FAILED
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public TaskResponse mapToResponse() {
        TaskResponse response = new TaskResponse();
        response.setTaskId(this.getId());
        response.setStatus(this.getStatus().name());

        // Only show output if it exists
        response.setOutputLog(this.getOutputLog());

        response.setSubmittedAt(this.getCreatedAt().toString());

        if (this.getFinishedAt() != null) {
            response.setFinishedAt(this.getFinishedAt().toString());
        }

        return response;
    }
}
