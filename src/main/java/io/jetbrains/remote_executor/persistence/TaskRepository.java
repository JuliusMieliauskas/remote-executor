package io.jetbrains.remote_executor.persistence;

import io.jetbrains.remote_executor.domain.Task;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {
}
