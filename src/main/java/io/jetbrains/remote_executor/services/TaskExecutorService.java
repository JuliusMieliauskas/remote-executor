package io.jetbrains.remote_executor.services;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.command.CreateContainerResponse;
import com.github.dockerjava.api.command.WaitContainerResultCallback;
import com.github.dockerjava.api.model.Frame;
import com.github.dockerjava.api.model.HostConfig;
import com.github.dockerjava.core.DefaultDockerClientConfig;
import com.github.dockerjava.core.DockerClientImpl;
import com.github.dockerjava.httpclient5.ApacheDockerHttpClient;
import io.jetbrains.remote_executor.domain.Task;
import io.jetbrains.remote_executor.persistence.TaskRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class TaskExecutorService {

    private final TaskRepository taskRepository;
    private final DockerClient dockerClient;

    public TaskExecutorService(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
        this.dockerClient = buildDockerClient();
    }

    /**
     * ASYNC EXECUTION: This method runs in a background thread.
     * The Controller calls this and returns immediately.
     */
    @Async
    public void executeTask(UUID taskId) {
        // 1. Fetch Task
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found"));

        log.info("Starting execution for Task ID: " + taskId);

        try {
            // 2. Update Status -> IN_PROGRESS
            task.setStatus(Task.Status.IN_PROGRESS);
            task.setStartedAt(Instant.ofEpochMilli(System.currentTimeMillis()));
            taskRepository.save(task);

            // 3. Configure Resources (CPU)
            long nanoCpus = (long) (task.getCpuRequest() * 1_000_000_000L);
            HostConfig hostConfig = HostConfig.newHostConfig()
                    .withNanoCPUs(nanoCpus);

            // 4. Create Container
            CreateContainerResponse container = dockerClient.createContainerCmd("alpine:latest")
                    .withCmd("/bin/sh", "-c", task.getScript()) // Run shell command
                    .withHostConfig(hostConfig)
                    .exec();

            log.info("Container created with ID: " + container.getId());

            String containerId = container.getId();

            // 5. Start Container
            dockerClient.startContainerCmd(containerId).exec();

            log.info("Container started with ID: " + containerId);

            WaitContainerResultCallback resultCallback = new WaitContainerResultCallback();

            // 6. Wait for Completion (Block the async thread, not the main thread). Timeout after 60 seconds to prevent hanging.
            dockerClient.waitContainerCmd(containerId)
                    .exec(resultCallback)
                    .awaitCompletion(60, TimeUnit.SECONDS);

            int exitCode = resultCallback.awaitStatusCode();

            // 7. Fetch Logs
            String logs = fetchLogs(containerId);

            // 4. Update Status based on Exit Code
            if (exitCode == 0) {
                task.setStatus(Task.Status.FINISHED);
            } else {
                task.setStatus(Task.Status.FAILED);
                logs += "\n[System] Process exited with code: " + exitCode;
            }

            task.setOutputLog(logs);

            // 8. Cleanup Container
            dockerClient.removeContainerCmd(containerId).exec();

        } catch (Exception e) {
            log.error("Task execution failed for ID: " + taskId, e);
            task.setStatus(Task.Status.FAILED);
            task.setOutputLog("Error: " + e.getMessage());
        } finally {
            // 10. Final Save
            task.setFinishedAt(Instant.ofEpochMilli(System.currentTimeMillis()));
            taskRepository.save(task);
        }
    }

    // --- Helper Methods ---
    private DockerClient buildDockerClient() {
        DefaultDockerClientConfig config = DefaultDockerClientConfig.createDefaultConfigBuilder().build();
        ApacheDockerHttpClient httpClient = new ApacheDockerHttpClient.Builder()
                .dockerHost(config.getDockerHost())
                .sslConfig(config.getSSLConfig())
                .build();
        return DockerClientImpl.getInstance(config, httpClient);
    }

    private String fetchLogs(String containerId) throws InterruptedException {
        StringBuilder logBuilder = new StringBuilder();

        dockerClient.logContainerCmd(containerId)
                .withStdOut(true)
                .withStdErr(true)
                .exec(new ResultCallback.Adapter<Frame>() {
                    @Override
                    public void onNext(Frame item) {
                        logBuilder.append(new String(item.getPayload()));
                    }
                }).awaitCompletion();

        return logBuilder.toString();
    }
}