package io.jetbrains.remote_executor.DTOs;

import lombok.Data;
import java.util.UUID;

@Data
public class TaskResponse {
    private UUID taskId;
    private String status;
    private String outputLog;
    private String submittedAt;
    private String finishedAt;
}