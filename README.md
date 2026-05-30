# Monolith

A fintech-themed role-based access control (RBAC) system built in Java 21 with a JavaFX GUI. The project explores capability-based security, sealed type hierarchies, generic result types, and file-backed persistence — all centred around a multi-role banking domain.

---

## Overview

Monolith simulates a neobank platform where four distinct roles (Customer, Support Staff, Manager, Admin) interact with two resource types (Accounts and Documents) across five access scopes (Public, Internal, Confidential, Private, System). Every access decision flows through a single policy engine. No role can bypass the access gate — it is structural, not optional.

The name _Monolith_ is a play on monolithic architecture — a deliberate design choice to keep all security logic in one place before it scales.

---

## Features

- **Role-based access control** — four roles, five scopes, one central `AccessPolicy` engine
- **Capability tokens** — `Capability<T extends Action>` with `Read` and `Write` subtypes; `Write extends Read` enforces subtype relationships at compile time
- **Creation token pattern** — `Account` and `Resource` can only be instantiated via their factories; the `CreationToken` constructor argument is unforgeable from outside the package
- **Sealed type hierarchy** — `AuthenticatedUser`, `AccessResult<T>`, and `Capability.Action` are all sealed, giving exhaustive `switch`/`instanceof` coverage
- **Monadic `AccessResult<T>`** — a sealed generic interface (`Allowed<T>` / `Denied<T>`) with PECS-correct `map` and `flatMap`; denial propagates without null checks or sentinel values
- **File-backed persistence** — every user and resource is serialised to JSON under `data/`; the app fully restores state on startup via `ResourceLoaderService`
- **SHA-256 authentication** — credentials are stored as hashed values in per-user `credentials.json` files; no global credential store
- **Structured logging** — two log files (`access.log` and `system_state.log`) via Logback; every access attempt is logged with user ID, role, resource, action, and result
- **JavaFX GUI** — MVC layout with a landing page, login, registration, role-scoped dashboard, and resource detail view
- **JMH benchmarks** — throughput and allocation benchmarks under `benchmarks/`
- **71 JUnit 5 tests** — including security penetration tests, concurrent factory tests, and a scope-role access matrix

---

## Architecture

```
src/main/java/uk/ac/gre/monolith/
├── core/
│   ├── models/          # User, Account, Resource, Role, AccessScope, SecureResource
│   ├── factories/       # UserFactory, AccountFactory, ResourceFactory (token-gated)
│   ├── AccessPolicy     # Sole policy engine — all access decisions delegate here
│   ├── AccessResult     # Sealed generic result type (Allowed / Denied) with map/flatMap
│   ├── Capability       # Generic token type (Read / Write sealed hierarchy)
│   ├── ResourceRegistry # Type-safe runtime resource store
│   └── SystemWideLogger # Structured Logback wrapper
├── services/
│   ├── AuthService      # SHA-256 login, registration, startup user index
│   ├── PersistenceService  # Async queue, JSON serialisation to data/
│   ├── ResourceLoaderService  # Startup resource hydration from data/
│   ├── SeedService      # Idempotent demo data seeder
│   └── ServiceManager   # Singleton lifecycle manager
├── controllers/         # MVC controllers (Landing, Login, Register, Dashboard, ResourceDetail)
├── views/               # JavaFX scenes (matching controllers above)
├── benchmarks/          # JMH throughput and allocation benchmarks
├── Launcher             # JavaFX entry point
└── Main                 # Application bootstrapper
```

---

## Access Control Rules

| Role          | PUBLIC | INTERNAL | CONFIDENTIAL | PRIVATE       | SYSTEM |
|---------------|--------|----------|--------------|---------------|--------|
| Customer      | R      | —        | —            | R/W (own)     | —      |
| Support Staff | R      | R        | —            | R/W (own)     | —      |
| Manager       | R      | R        | R            | R/W (own)     | —      |
| Admin         | R/W    | R/W      | R/W          | R/W           | R/W    |

Write access for non-admin roles is always restricted to owned resources. Accounts are hardcoded to `PRIVATE` scope.

---

## Getting Started

### Prerequisites

- Java 21+
- Maven 3.8+

### Build

```bash
mvn compile
```

### Run

```bash
mvn javafx:run
```

### Format

```bash
mvn spotless:apply
```

### Test

```bash
mvn test
```

---

## Demo Data

Click **Seed Demo Data** on the landing page to create five accounts across all four roles:

| Username   | Password   | Role          |
|------------|------------|---------------|
| admin1     | password   | ADMIN         |
| manager1   | password   | MANAGER       |
| support1   | password   | SUPPORT_STAFF |
| customer1  | password   | CUSTOMER      |
| customer2  | password   | CUSTOMER      |

Seeding is idempotent — clicking multiple times will not create duplicate accounts. User data is persisted to `data/` and restored on the next startup.

---

## Key Design Decisions

**Why a single policy engine?**  
All access calls — `Account.getBalance`, `Resource.getContent`, `ResourceRegistry.getAccount` — delegate to `AccessPolicy.evaluate()`. Changing a rule in one place changes it everywhere. There is no duplicated gate logic scattered across models.

**Why `AccessResult<T>` instead of exceptions or nulls?**  
The caller is forced to handle both outcomes. `flatMap` chains read and write in one expression — if the read is denied, the write is never attempted and the balance is never mutated. The sealed interface guarantees exhaustive handling.

**Why `CreationToken`?**  
`Account` and `Resource` constructors require a `CreationToken` that only their respective factory holds. `new Account(null, ...)` throws `SecurityException`. Direct instantiation is blocked at compile time, not by a runtime permission check.

---

## Notes

This repository is a clean public copy with no prior commit history. The project was originally developed as an academic exercise in Java security design patterns. The source code, architecture, and documentation were written by the author; the JavaFX UI layer was partially scaffolded with AI assistance.
