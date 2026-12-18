# LifeAssistant | Portfolio demo

[Описание на русском](docs/README_RU.md)

LifeAssistant is a personal productivity project for managing tasks and everyday routines. This repository is a deliberately small, standalone **AI-assisted educational demonstration**, inspired by the original project's task module. The original application remains private.

## What is demonstrated

- Java task model: title, priority, status, estimated duration and completion time.
- HTTP endpoints to create, list, retrieve, update, complete and delete tasks.
- Input validation, status filtering and meaningful HTTP status codes.
- In-memory storage and repeatable automated checks.

The original private application uses Java, Spring Boot, PostgreSQL, Flyway and React/TypeScript. This public demo uses **Java 21 and the JDK HTTP server only**; it does not contain the original backend, database, AI provider integrations, personal information or production credentials. See [architecture notes](docs/ARCHITECTURE.md).

## Run locally

Requirements: JDK 21 (a newer compatible JDK also works). No Maven, database, API keys or external dependencies are needed.

```sh
javac --add-modules jdk.httpserver -d out src/demo/Task.java src/demo/TaskStore.java src/demo/TaskApi.java tests/demo/ApiTest.java
java --add-modules jdk.httpserver -cp out demo.ApiTest
java --add-modules jdk.httpserver -cp out demo.TaskApi
```

The server listens on `127.0.0.1:8080`. Use Ctrl+C to stop it. On Windows, run the same commands in a terminal from the repository root.

```sh
curl http://127.0.0.1:8080/api/v1/tasks
curl -X POST http://127.0.0.1:8080/api/v1/tasks \
  --data-urlencode 'title=Review Java' \
  --data 'priority=MEDIUM&estimateMinutes=30'
```

Windows PowerShell users can use `curl.exe` instead of `curl`. Copy the returned `id` to try the remaining routes:

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/tasks` | List tasks; optional `?status=TODO` or `?status=COMPLETED` |
| POST | `/api/v1/tasks` | Create a task (form-encoded request) |
| GET | `/api/v1/tasks/{id}` | Read a task |
| PUT | `/api/v1/tasks/{id}` | Update title, priority and estimate (form-encoded request) |
| POST | `/api/v1/tasks/{id}/complete` | Mark complete |
| DELETE | `/api/v1/tasks/{id}` | Delete a task |

Responses containing data or errors use JSON. For this simplified demo, POST/PUT task fields use `application/x-www-form-urlencoded` instead of the original application's JSON DTOs.

## About my contribution

I am a second-year Software Engineering student studying Java backend development. In the original project I worked with AI coding assistants to specify requirements, guide implementation, review results and investigate issues. This standalone demo and its documentation were also prepared with AI assistance. My independent programming skills are still developing; this is a learning portfolio, not a claim of production-level expertise.

## Scope and safety

The demo uses only fictional sample data and stores tasks in memory. No authentication, persistence, TLS or production hardening is provided. It is intended for local evaluation only; do not expose the server to the internet. No open-source license has been selected for this repository; third-party reuse is not granted by this README.
