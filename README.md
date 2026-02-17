## Remote Code Executor Service

A Spring Boot service that leverages Docker to execute arbitrary shell scripts in isolated, resource-limited containers.

### Features

* **Isolation:** Every task runs in a fresh, short-lived Docker container.
* **Resource Management:** CPU limits enforced via Docker.
* **Asynchronous Processing:** Non-blocking execution using Spring `@Async`.
* **Persistence:** Task history and logs stored in H2 (File-based).

### Architecture

1. **REST API:** Receives a script (Multipart File) and resource specs.
2. **Service Layer:** Updates DB status to `IN_PROGRESS` and triggers async execution.
3. **Docker Integration:** Uses `docker-java` to launch `alpine` container with `NanoCPUs` limits, and start it.
4. **Observer:** Waits for the exit code, captures logs, and updates the task status.

### Running the Service

**Prerequisites for local launch:**

* Java 21
* Docker Engine / Desktop (with Alpine image available, you can get it by running `docker pull alpine`)
* Maven

**Run Local:**

```bash
mvn clean spring-boot:run
```

### Example

Inside `test_scripts` directory, you can find `demo_live.sh` script which launches three tasks. 
One of them is supposed to complete quickly, the other a little slower, and the last one is expected to fail.
To launch this script, you should first ensure Springboot is running, and then simple run `./demo_live.sh` from the terminal. You should see the logs in the terminal.

They may look like this:
```azure
==========================================
      REMOTE EXECUTOR LIVE DEMO
==========================================

Starting three tasks with different runtimes (one will fail)...
Submitting: Task 1 (3s run)
Submitting: Task 2 (5s run)
Submitting: Task 3 (intentional failure, exit 42)
Received Task IDs: e07e3f65-d0b4-4ba7-88a2-a11596d80896, 24659b53-357c-4014-8860-cfcce901066e, 3f8ec9fd-8b66-446d-b9dc-da805f7683bd

Waiting 4 seconds before first status poll...
First status poll (status only):
Task e07e3f65-d0b4-4ba7-88a2-a11596d80896 Status: FINISHED
Task 24659b53-357c-4014-8860-cfcce901066e Status: IN_PROGRESS
Task 3f8ec9fd-8b66-446d-b9dc-da805f7683bd Status: FAILED

Waiting 2 seconds before second status poll...
Second status poll (with logs):
Task e07e3f65-d0b4-4ba7-88a2-a11596d80896 Status: FINISHED
Output Logs for e07e3f65-d0b4-4ba7-88a2-a11596d80896:
---------------------------------------------------
Hello World! Task 1 Done
---------------------------------------------------
Task 24659b53-357c-4014-8860-cfcce901066e Status: FINISHED
Output Logs for 24659b53-357c-4014-8860-cfcce901066e:
---------------------------------------------------
Hello World! Task 2 Done
---------------------------------------------------
Task 3f8ec9fd-8b66-446d-b9dc-da805f7683bd Status: FAILED
Output Logs for 3f8ec9fd-8b66-446d-b9dc-da805f7683bd:
---------------------------------------------------
[fail_task] Starting failing script
[fail_task] This is a stdout log line
[fail_task] Simulated error: something went wrong
[fail_task] Exiting with code 42

[System] Process exited with code: 42
---------------------------------------------------

==========================================
      DEMO COMPLETE
==========================================
```

### Example with remote executor

The following was done to make sure the service works with remote target as expected by task requirements:

1. The service was built into JAR and deployed on an EC2 instance with Docker installed.
2. AWS Security Group was configured to allow incoming traffic on the port where the service is running.
3. The `demo_live.sh` script was modified to point to the remote service URL instead of localhost.
4. While the service was running on EC2, another terminal was launched with `docker stats` command which monitors currently running dockers. 
5. When requests from `demo_live.sh` were sent, we could see the new containers being created and running on EC2 instance, and then disappearing after they finished their execution.

The following GIF demonstrates three terminals (2 on AWS, 1 local), which shows Springboot service running, launch of demo bash script, and live view of `docker stats` on AWS which confirms that containers are being created and removed as expected.
![Remote Executor Demo](./example/remote-executor-example-AWS.gif)