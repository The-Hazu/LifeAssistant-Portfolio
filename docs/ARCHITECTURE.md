# Architecture notes

## Original project (private)

The original LifeAssistant task module has a Spring REST controller, a service with transactional operations, a JPA entity, and a repository. The inspected task API supports creating, listing, retrieving, updating, completing and deleting tasks. Its list endpoint supports pagination and sorting. The task entity includes validation of a nonblank title and positive time estimate, a TODO/COMPLETED state, LOW/MEDIUM/HIGH priorities and optimistic versioning. These are properties of the original source, not claims that this public demo reproduces everything.

Typical request path:

```text
React / TypeScript frontend
  -> HTTP request
  -> Spring Boot REST controller
  -> Task service
  -> JPA repository
  -> PostgreSQL
  <- response through the backend
```

Flyway manages database schema migrations. The original application also includes other productivity modules and AI integrations, which are deliberately not included here.

## Public demo

```text
HTTP client -> TaskApi -> TaskStore -> immutable Task record
                           |
                           +-- synchronized, in-memory map
```

- `Task.java`: immutable data model and validation.
- `TaskStore.java`: task lifecycle and storage operations.
- `TaskApi.java`: local HTTP server, input parsing and JSON response serialization.
- `ApiTest.java`: exercises the store and the HTTP routes against an ephemeral local port.

The public demo reimplements a small part of the task contract using Java 21 standard libraries. It is newly generated example code, not an export of the private repository. It omits the original persistence, user account handling, concurrency version checks, advanced query support and AI features. The data is ephemeral, not synchronized across processes, and intentionally bounded. Requests use form encoding and responses use JSON to avoid external parsers in this small example.
