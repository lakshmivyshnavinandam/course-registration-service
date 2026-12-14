# AI-Assisted Engineering Record

## Purpose

AI was used as an engineering assistant for initial design, implementation, test planning, debugging, and documentation. Suggestions were reviewed and adjusted against the project requirements and the candidate's decisions. The implementation was verified with JUnit and MockMvc tests.

## Step-by-Step Progress

### Step 1 — Define the course-registration slice

**Prompt sent:**

> Propose the simplest Java 21 Maven project layout using only standard JDK collections and JUnit 5 for a single course offering supporting enroll, drop, and FIFO waitlist promotion. Keep it strictly in-memory with no frameworks, databases, or web layers.

**AI response summary:**

- Proposed a bounded in-memory offering service, JDK collection-based state, focused tests, and explicit policy assumptions.
- Suggested documenting the service boundary, waitlist behavior, and limitations.

**Review outcome:**

- **Accepted:** Single offering, in-memory state, and standard JDK collections.
- **Changed later:** The user subsequently asked for a Spring Web MVC REST API. The final project includes that web layer, so it no longer follows the original no-framework instruction.
- **Verified independently:** Service behavior and state invariants are covered by JUnit tests.

### Step 2 — Clarify promotion rules and document scenarios

**Clarifications and options discussed:**

- **Promotion order:** The AI asked how to select a learner when the waitlist contains both eligible and ineligible candidates. The candidate selected the earliest eligible candidate in FIFO order, rather than blocking promotion behind an ineligible candidate at the head.
- **Skipped ineligible candidates:** The AI asked whether an ineligible candidate should be removed or retained when skipped. The candidate selected retaining them on the waitlist in their original relative order while continuing to search for the next eligible candidate.
- **Waitlist assumptions:** The AI raised how to handle eligibility changes for an existing waiter. The selected behavior was to update that candidate's eligibility without changing their queue position; when a waiter becomes eligible and a seat is open, eligible waitlisted candidates are promoted in FIFO order.

After these decisions, the AI generated a scenario outcomes table covering enrollment, duplicates, eligibility changes, drops, and FIFO promotion. The candidate asked for the table to be added to `DESIGN.md` and for its promotion-policy and state/invariant sections to match.

The candidate later clarified that ineligible learners should always join the waitlist, even when seats are open. The candidate selected immediate FIFO promotion among eligible waitlisted learners whenever a seat is available, including when a waitlisted learner becomes eligible.

**AI response summary:**

- Presented policy alternatives and clarified the consequences for FIFO order and waitlist state.
- Generated a table of scenario inputs, state transitions, and expected results.

**Review outcome:**

- **Accepted:** Retain ineligible waiters and skip them while searching for the earliest eligible learner, preserving their relative queue order.
- **Requested:** Add the generated scenarios table to `DESIGN.md` and align the promotion policy and invariants with it.
- **Refined:** Eligibility values were later renamed from `MET`/`UNMET` to `ELIGIBLE`/`INELIGIBLE` at the user's request.
- **Selected:** Always waitlist ineligible learners, regardless of available capacity; immediately promote eligible waitlisted learners in FIFO order when seats are open.
- **Verified independently:** Service tests cover eligibility, duplicates, queue-position updates, drops, and FIFO promotion.

### Step 3 — Add the REST API and separate responsibilities

**Prompt sent:**

> Implement the project folder structure as per Spring Web MVC (REST API) with a controller, add enrollment, drop, waitlisting strategies into a service layer.
> Add test cases for the REST API and service-layer enrollment, drop, and waitlist behavior.

**AI response summary:**

- Proposed a Spring MVC controller delegating to a service that owns enrollment, dropping, waitlist, and promotion behavior.
- Recommended request/response DTOs and keeping the service in-memory.
- Added test coverage for API flows and service-layer behavior.

**Review outcome:**

- **Accepted:** Spring MVC API and service-layer state transitions.
- **Refined:** The user asked for a minimal controller and then requested that HTTP result mapping live in a separate mapper package.
- **Verified independently:** MockMvc tests cover the API flows; mapper unit tests cover HTTP status/body mapping.

### Step 4 — Address concurrency implementation

**Prompt sent:**

> Implement concurrency so enrollment remains correct in a distributed system

Follow-up requests covered missing request bodies, missing eligibility status, malformed JSON cases

**AI response summary:**

- Added synchronized service operations and concurrent tests for distinct enrollments and simultaneous requests for the same learner.
- Explained that synchronization protects concurrent calls only within one JVM. It does not coordinate multiple application instances; distributed operation would require shared persistent state and transaction/locking or another coordination mechanism.

**Review outcome:**

- **Accepted:** In-process synchronization and concurrent tests for the submitted in-memory application.
- **Not implemented:** Cross-instance/distributed coordination or shared persistence, because this project remains in-memory and those capabilities require infrastructure outside its scope. This limitation is documented in `README.md` and `DESIGN.md`.
- **Verified independently:** The complete Maven test suite passes under JDK 21.

### Step 5 — Document setup and API usage

**Prompt sent:**

> Update `README.md` to begin with an application overview and include prerequisites and setup, configuration, assumptions, deliverables, REST endpoint usage, and out-of-scope extensions.

**AI response summary:**

- Recommended documenting the application purpose, prerequisites, setup/run/test commands, configuration, assumptions, endpoints, deliverables, and possible extensions.

**Review outcome:**

- **Accepted:** README setup and API documentation.
- **Verified independently:** README endpoint fields, status codes, and capacity configuration were checked against the implementation.

## Verification Evidence

Run from the project root using JDK 21:

```shell
mvn clean test
```

The latest recorded run passed **21 tests, 0 failures, 0 errors, and 0 skipped**. Coverage includes enrollment, open-capacity ineligible waitlisting, FIFO promotion, eligibility updates, drops, invalid and duplicate requests, concurrent enrollment, REST validation, and response mapping. The candidate also exercised REST enrollment and drop endpoints directly using browser developer tools.

## Summary

The candidate retained ownership of the design and implementation decisions throughout the work. AI suggestions informed the initial service design, waitlist-policy discussion, implementation, testing, and documentation; the candidate assessed and adjusted those suggestions to match the requirements. The candidate chose Spring Web MVC, established the final rule that ineligible learners stay queued until they become eligible, and requested tests covering every scenario documented in the design. The candidate also exercised the REST API directly from browser developer tools, including enrollment and drop requests. The resulting behavior was further checked with the JUnit and MockMvc suite (`mvn clean test`: 21 tests passed).
