package io.jetbrains.remote_executor.controllers;

import io.jetbrains.remote_executor.DTOs.TaskResponse;
import io.jetbrains.remote_executor.domain.Task;
import io.jetbrains.remote_executor.persistence.TaskRepository;
import io.jetbrains.remote_executor.services.TaskExecutorService;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

@AllArgsConstructor
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskRepository taskRepository;
    private final TaskExecutorService taskExecutorService;

    /**
     * Endpoint to upload a script file.
     * URL: POST /api/tasks
     * Content-Type: multipart/form-data
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TaskResponse> submitTask(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "cpuCount", defaultValue = "1.0") Double cpuCount
    ) throws IOException {

        // 1. Read the content of the uploaded file into a String
        // (For huge files, we would save to disk, but for scripts, memory is fine)
        String scriptContent = new String(file.getBytes(), StandardCharsets.UTF_8);

        // 2. Create the Entity
        Task task = new Task();
        task.setScript(scriptContent);
        task.setCpuRequest(cpuCount);
        task.setStatus(Task.Status.QUEUED);
        task.setCreatedAt(Instant.now());

        // 3. Save & Execute (Same as before)
        Task savedTask = taskRepository.save(task);
        taskExecutorService.executeTask(savedTask.getId());

        return ResponseEntity.accepted().body(savedTask.mapToResponse());
    }

    /**
     * Endpoint to check the status of a task.
     * URL: GET /api/tasks/{id}
     */
    @GetMapping("/{id}")
    public ResponseEntity<TaskResponse> getTaskStatus(@PathVariable UUID id) {
        return taskRepository.findById(id)
                .map(task -> ResponseEntity.ok(task.mapToResponse()))
                .orElse(ResponseEntity.notFound().build());
    }

}