package io.jetbrains.remote_executor;

import io.jetbrains.remote_executor.domain.Task;
import io.jetbrains.remote_executor.persistence.TaskRepository;
import io.jetbrains.remote_executor.services.TaskExecutorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.util.UUID;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// 1. Starts the full Spring Context (Real DB, Real Docker Client)
@SpringBootTest
class TaskIntegrationTest {

    @Autowired
    private TaskExecutorService taskExecutorService;

    @Autowired
    private TaskRepository taskRepository;

    @Test
    void testRealDockerExecution() {
        // --- GIVEN ---
        // Create a real task in the in-memory DB
        Task task = new Task();
        task.setScript("sleep 1 && echo 'Integration Test Successful'");
        task.setCpuRequest(0.5);
        task.setStatus(Task.Status.QUEUED);

        task = taskRepository.save(task);
        UUID taskId = task.getId();

        // --- WHEN ---
        // Trigger the async execution
        taskExecutorService.executeTask(taskId);

        // --- THEN ---
        // Since it's async, we must wait for it to finish.
        // We poll the DB every 500ms until the condition is met or 20s pass.
        await()
                .atMost(Duration.ofSeconds(20)) // Timeout after 20 seconds
                .pollInterval(Duration.ofMillis(500)) // Check every 0.5 seconds
                .until(() -> {
                    // Fetch the latest state from DB
                    Task t = taskRepository.findById(taskId).orElseThrow();
                    System.out.println("Current Status: " + t.getStatus());

                    // Keep waiting until status is FINISHED or FAILED
                    return t.getStatus() == Task.Status.FINISHED
                            || t.getStatus() == Task.Status.FAILED;
                });

        // Final Assertions
        Task finalTask = taskRepository.findById(taskId).orElseThrow();

        // 1. Check it finished successfully
        assertEquals(Task.Status.FINISHED, finalTask.getStatus(),
                "Task failed with error: " + finalTask.getOutputLog());

        // 2. Check the actual output from the Docker container
        assertTrue(finalTask.getOutputLog().contains("Integration Test Successful"));
    }
}
