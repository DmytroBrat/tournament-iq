# ArtiSyn Implementation Harness — Engineering Experience Report

## 1. Overview

**Project:** TournamentIQ — Smart Football Tournament Management Platform

**Repository:** https://github.com/DmytroBrat/tournament-iq/

**AI Development Assistant:** OpenAI Codex

**Engineering Harness:** DataArt ArtiSyn Implementation Harness

### Objective

The objective of this assignment was to evaluate the ArtiSyn Implementation Harness in a practical software development scenario and create a reusable demonstration application that could support further engineering experiments.

Rather than focusing exclusively on AI-generated code, the goal was to explore a structured AI-assisted development approach covering:

- Project context discovery.
- Engineering conventions and architecture governance.
- Requirements analysis.
- Technical design and evaluation of alternatives.
- Implementation planning.
- Software development.
- Automated verification.
- Architecture documentation.
- Knowledge preservation for future development.

## 2. Why TournamentIQ?

TournamentIQ is a football tournament management application designed to simplify tournament organization and match scheduling.

I selected this domain because it combines an easily understandable business problem with meaningful engineering challenges.

Tournament scheduling involves multiple constraints, resource allocation, algorithmic decisions, data consistency and business invariant verification.

This makes TournamentIQ a suitable platform for evaluating ArtiSyn beyond simple CRUD functionality.

Additionally, the application provides numerous opportunities for future development, making it suitable as a shared ArtiSyn demonstration environment.

## 3. Initial Application Baseline

Before introducing the selected feature through ArtiSyn, a functional baseline application was established.

The initial application supported:

- Football tournament creation and management.
- Team registration.
- Football field registration.
- Manual match scheduling.
- Tournament schedule visualization.
- Persistent storage.
- Reproducible local deployment using Docker Compose.
- Synthetic demonstration data.
- Basic automated testing.

The application was designed as a modular monolith using the following technology stack:

| Component | Technology |
|---|---|
| Backend | Java 21, Spring Boot |
| Frontend | React, TypeScript, Vite |
| UI | Tailwind CSS |
| Database | PostgreSQL |
| Database migrations | Flyway |
| Persistence | Spring Data JPA |
| Backend testing | JUnit, Testcontainers |
| Local environment | Docker Compose |
| AI development | OpenAI Codex |
| Engineering harness | ArtiSyn |

The baseline provided a working foundation for evaluating how ArtiSyn supports the evolution of an existing application.

## 4. Selected Engineering Task

### TQ-001 — Constraint-Based Round-Robin Schedule Generation

The feature selected for implementation through ArtiSyn was automatic football tournament schedule generation.

### Business Problem

Manually scheduling a football tournament becomes increasingly difficult as the number of teams, football fields and scheduling constraints grows.

The tournament organizer must ensure that:

- Every team plays against every other team exactly once.
- Teams do not participate in overlapping matches.
- Football fields are not double-booked.
- Teams receive sufficient rest between matches.
- Football fields have sufficient turnaround time.
- All matches fit within the available tournament dates and playing windows.

These constraints create a scheduling problem that requires more than straightforward data manipulation.

### User Story

As a football tournament organizer, I want to automatically generate a valid round-robin match schedule so that I can organize a tournament without scheduling conflicts or insufficient team rest.

### Expected Outcome

The application should generate a complete and valid tournament schedule based on user-defined configuration, provide a preview for review, and allow the organizer to persist the schedule safely.

The original requirements are available in [TQ-001](requirements/TQ-001.md).

## 5. How ArtiSyn Was Used

### 5.1. Harness Initialization and Project Personalization

ArtiSyn was integrated into the existing TournamentIQ repository using OpenAI Codex.

The initial bootstrap was performed using:

```text
$implementation-harness launch
```

The purpose of this stage was to establish a persistent engineering context for the project.

The harness analyzed the existing application and established project-specific engineering artifacts, including:

- Project instructions.
- Engineering skills.
- Architecture documentation.
- Engineering conventions.
- Operational knowledge and supporting references.
- Harness execution state.

Instead of repeatedly providing the entire application context to the AI assistant, the project now maintains reusable engineering knowledge directly within the repository.

### 5.2. Engineering Conventions

Project-wide engineering conventions were defined to guide AI-assisted development and establish consistent expectations for future implementation tasks.

The main architectural principles included:

- Modular monolith architecture.
- Package organization by business capability.
- Separation of domain logic, application services and infrastructure.
- Framework-independent business algorithms.
- Explicit transaction boundaries.
- PostgreSQL as the persistent source of truth.
- Flyway-managed database migrations.
- Consistent REST error handling.
- Deterministic automated testing.
- Independent verification of business invariants.
- Reproducible local development.

The intention was to ensure that AI-generated changes followed established project standards rather than introducing unrelated architectural patterns or unnecessary dependencies.

### 5.3. Requirements and Technical Design

The scheduling feature was defined as a dedicated engineering task with explicit functional requirements, non-functional requirements, acceptance criteria and scope limitations.

The design focused on several important engineering questions:

- How should unique round-robin fixtures be generated?
- How should matches be assigned to football fields and time windows?
- How can scheduling constraints be enforced?
- How can the algorithm remain deterministic?
- How should unsuccessful generation be classified?
- How can schedule correctness be verified independently?
- How can a generated schedule be persisted safely?
- How should concurrent modifications be handled?

The requirements were maintained within the repository, providing a stable reference for implementation and verification.

### 5.4. Development Lifecycle

ArtiSyn's development workflow was used to guide the implementation of TQ-001.

The development approach covered:

1. Understanding the requirements and existing project context.
2. Preparing the implementation plan.
3. Evaluating architectural implications.
4. Implementing the scheduling functionality.
5. Verifying the implementation against business requirements.
6. Reviewing and documenting the resulting architecture.

The feature involved coordinated changes across the backend, frontend, domain model, REST API, validation logic and persistence layer.

An important aspect of this process was maintaining consistency between the original requirements, implementation and permanent project documentation.

## 6. Key Engineering Decisions

### 6.1. Constraint Satisfaction Problem

Automatic tournament scheduling was modeled as a Constraint Satisfaction Problem (CSP).

The scheduling engine must find an assignment of football fixtures to available football fields and time slots while satisfying all mandatory constraints.

The selected approach separates fixture generation from the scheduling process.

The Berger circle method is used to generate unique round-robin fixtures, including tournaments with an odd number of teams.

The scheduling engine then searches for valid fixture assignments within the available candidate space.

A most-constrained-first strategy is used to prioritize fixtures with fewer feasible scheduling options.

This approach provides a more flexible foundation than a straightforward first-available-slot algorithm.

### 6.2. Deterministic Execution

Deterministic behavior was an important requirement.

Identical normalized input parameters should produce the same successful scheduling result.

The implementation uses stable ordering of fixtures, football fields and candidate time slots.

Deterministic execution improves:

- Reproducibility.
- Automated testing.
- Debugging.
- Regression analysis.
- Demonstration reliability.

### 6.3. Independent Schedule Validation

The scheduling algorithm is not treated as the sole source of truth regarding schedule correctness.

A separate validation mechanism verifies the generated schedule against the original business constraints.

The validator checks:

- Fixture completeness.
- Unique team pairings.
- Valid team and field membership.
- Team scheduling conflicts.
- Football field conflicts.
- Match duration.
- Minimum team rest.
- Field turnaround intervals.
- Tournament playing windows.

This separation reduces the risk of treating a successfully completed algorithm execution as proof of business correctness.

### 6.4. Explicit Failure Classification

A scheduling algorithm may fail for different reasons.

It is important to distinguish between a mathematically impossible configuration and a search process that could not find a solution within its execution limits.

The implementation distinguishes several failure scenarios, including:

| Failure | Description |
|---|---|
| `INVALID_CONFIGURATION` | The supplied configuration is invalid or exceeds supported limits. |
| `INSUFFICIENT_THEORETICAL_CAPACITY` | Available playing time and fields cannot accommodate the required number of matches. |
| `PROVEN_INFEASIBLE` | The complete supported candidate search space has been exhausted without finding a valid solution. |
| `SEARCH_LIMIT_EXHAUSTED` | The deterministic search budget has been reached without establishing infeasibility. |
| `SCHEDULE_STATE_CONFLICT` | The tournament state prevents the generated schedule from being saved safely. |

This distinction provides more accurate feedback to the tournament organizer and avoids misleading conclusions about scheduling feasibility.

### 6.5. Preview and Explicit Persistence

Schedule generation and persistence were separated into two operations.

The organizer can generate and inspect a schedule without modifying persistent data.

Only after reviewing the generated proposal does the organizer explicitly save it.

This separation improves usability and protects existing tournament data from unintended modifications.

### 6.6. Atomic Persistence and Concurrency Protection

Saving a generated schedule is performed transactionally.

The application locks the tournament record, reloads the relevant state and independently validates the submitted schedule before persistence.

The implementation protects against scenarios such as:

- Multiple concurrent schedule save requests.
- Changes to registered teams.
- Existing manually scheduled matches.
- Changes to relevant tournament state.

A partial or invalid generated schedule must not be persisted.

### 6.7. Architecture Independence

The core scheduling domain is separated from Spring, HTTP and database infrastructure.

This allows the scheduling algorithm and its business constraints to be tested independently.

It also provides a foundation for introducing alternative scheduling strategies or external constraint solvers in the future without redesigning the entire application.

## 7. Implemented Functionality

The completed feature extends TournamentIQ with:

- Automatic single round-robin fixture generation.
- Support for tournaments with 2 to 12 teams.
- Support for odd and even team counts.
- Configurable tournament dates.
- Configurable daily playing windows.
- Football field selection.
- Configurable match duration.
- Configurable minimum team rest.
- Field turnaround constraints.
- Time-zone-aware scheduling.
- Deterministic constraint-based scheduling.
- Independent schedule validation.
- Read-only schedule preview.
- Explicit schedule persistence.
- Structured failure reporting.
- Concurrent modification protection.

The functionality is available through the web application and REST API.

## 8. Verification and Quality Assurance

Verification focused on business correctness rather than code generation alone.

The testing approach includes backend unit tests, REST integration tests using PostgreSQL Testcontainers, frontend tests and application build verification.

The main verification scenarios include:

| Scenario | Expected behavior |
|---|---|
| Eight registered teams | Generate 28 unique matches. |
| Odd number of teams | Generate all required pairings without synthetic participants. |
| Identical normalized input | Produce identical successful scheduling results. |
| Overlapping team matches | Reject the invalid schedule. |
| Overlapping football field assignments | Reject the invalid schedule. |
| Insufficient team rest | Reject the invalid schedule. |
| Insufficient theoretical capacity | Return an explicit failure. |
| Search budget exhaustion | Return a distinct search-limit failure. |
| Schedule preview | Do not modify persistent data. |
| Invalid schedule persistence | Reject the operation without partial writes. |
| Concurrent schedule persistence | Protect tournament data consistency. |
| Existing tournament matches | Prevent unintended schedule replacement. |

The independent validator provides an additional verification layer between schedule generation and persistence.

The repository contains automated tests and instructions for reproducing the verification process locally.

## 9. Experience and Observations

### 9.1. Structured AI-Assisted Development

The main value of ArtiSyn is its ability to establish a structured engineering workflow around an AI coding assistant.

The development process becomes more than a sequence of isolated prompts.

Requirements, engineering conventions, implementation decisions, architectural knowledge and verification activities become part of the project context.

This is particularly valuable when a project contains non-trivial business logic and requires consistent implementation across multiple application layers.

### 9.2. Persistent Project Knowledge

A valuable aspect of the harness is the preservation of engineering knowledge in repository-based artifacts.

Architectural documentation and engineering conventions provide a reusable context for future development tasks.

This reduces dependency on the original developer's conversation history and makes the project more suitable for collaboration between multiple developers and AI agents.

### 9.3. Architecture Governance

The scheduling feature required decisions involving algorithm selection, transaction management, domain boundaries, validation and error handling.

ArtiSyn provides a framework for maintaining these decisions within the engineering process rather than treating them as incidental implementation details.

The resulting architecture documentation can also serve as a reference for subsequent changes.

### 9.4. Human-in-the-Loop Development

AI-assisted implementation does not eliminate the need for engineering judgment.

The developer remains responsible for:

- Defining the business problem.
- Establishing architectural boundaries.
- Evaluating technical alternatives.
- Controlling implementation scope.
- Reviewing generated changes.
- Assessing verification evidence.
- Accepting the final result.

ArtiSyn provides structure for this collaboration between the developer and the AI assistant.

### 9.5. Initial Onboarding Cost

One practical challenge encountered during the assignment was the resource consumption of the initial bootstrap.

The initial execution of the ArtiSyn launch process exhausted the available Codex usage allowance before feature development could proceed.

The bootstrap performs substantial engineering work, including project discovery, context generation, documentation and harness personalization.

While these activities can provide long-term benefits, the initial cost may be significant for developers using subscription-based AI development tools, particularly when working with relatively small demonstration applications.

This experience highlighted an opportunity to improve the resource efficiency and transparency of the onboarding process.

## 10. Proposed ArtiSyn Improvement

### Budget-Aware Harness Execution

Based on the practical experience with TournamentIQ, I propose introducing a more resource-aware approach to harness initialization and lifecycle execution.

The goal is to reduce the initial adoption cost while preserving the benefits of structured engineering governance.

Potential improvements include:

| Improvement | Expected benefit |
|---|---|
| Lightweight bootstrap profile | Reduce initialization overhead for small applications. |
| Full bootstrap profile | Preserve comprehensive engineering capabilities for complex projects. |
| Resource consumption estimation | Help developers understand the expected cost before starting a lifecycle. |
| Stage-level resource metrics | Identify the most resource-intensive activities. |
| Budget-aware checkpoints | Allow execution to stop safely before usage limits are exhausted, where provider information permits. |
| Incremental artifact generation | Avoid regenerating valid and unchanged engineering artifacts. |
| Explicit recovery experience | Make existing recovery mechanisms easier to discover and use. |

ArtiSyn already provides mechanisms for maintaining execution state and recovering interrupted work.

The proposed improvement therefore focuses on resource awareness, incremental execution and usability rather than introducing an entirely new recovery mechanism.

A lightweight profile could be particularly useful for shared demonstration projects, proof-of-concept applications and teams evaluating the harness for the first time.

### Expected Benefits

- Lower initial adoption barriers.
- More predictable AI resource consumption.
- Reduced unnecessary regeneration of project knowledge.
- Improved developer experience.
- More efficient experimentation with the harness.
- Better accessibility for developers using subscription-based AI tools.

## 11. Future Development Opportunities

TournamentIQ was intentionally designed as an extensible demonstration application rather than a single-use prototype.

Future engineering tasks could include:

| Feature | Engineering scenario |
|---|---|
| Automatic tournament standings | Business rules and tie-breaking algorithms |
| Group-stage tournaments | Domain modeling |
| Knockout brackets | State transitions |
| Automatic schedule adjustments | Constraint optimization |
| Referee assignment | Resource allocation |
| Team-specific availability | Advanced scheduling constraints |
| Live match results | Real-time communication |
| Tournament notifications | Asynchronous processing and retries |
| Player statistics | Data aggregation and analytics |
| Advanced scheduling optimization | Algorithm evaluation and performance |
| AI tournament assistant | LLM and tool integration |

Each feature provides an opportunity to evaluate additional ArtiSyn capabilities and engineering scenarios.

The existing project context, architecture documentation and engineering conventions can serve as a foundation for these future development tasks.

## 12. Conclusion

The TournamentIQ assignment demonstrates how ArtiSyn can be used to evolve an existing application through a structured AI-assisted engineering process.

The selected feature introduced a meaningful algorithmic challenge involving constraint satisfaction, deterministic execution, independent validation, failure handling and transactional consistency.

The outcome is not limited to a working scheduling feature. It also includes reusable project knowledge, architecture documentation, engineering conventions and automated verification mechanisms.

The experience highlighted both the value of structured harness-based development and opportunities to improve its resource efficiency and onboarding experience.

TournamentIQ provides a practical foundation for further experimentation with ArtiSyn across increasingly complex engineering scenarios.

The most important takeaway is that effective AI-assisted development requires more than code generation. It requires explicit engineering context, controlled decision-making, independent verification and maintainable project knowledge.

## 13. References

- [TournamentIQ Repository](https://github.com/DmytroBrat/tournament-iq/)
- [Local Setup and Application Documentation](README.md)
- [TQ-001 — Original Requirements](requirements/TQ-001.md)
- [Architecture and Engineering Documentation](docs/)
- [Generated Scheduling Architecture](docs/System%20Architecture%20(LLD)/API/Generated%20Scheduling.md)
- [ArtiSyn Implementation Harness](https://dataart.github.io/artisyn-implementation-harness/)
