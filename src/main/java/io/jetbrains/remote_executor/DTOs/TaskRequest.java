package io.jetbrains.remote_executor.DTOs;

import lombok.Data;

@Data
public class TaskRequest {
    private String script;
    private Double cpuCount; // 0.5 for half CPU, 1 for one CPU, etc.
}
