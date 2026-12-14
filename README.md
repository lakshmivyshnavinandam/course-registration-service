# Course Registration

## Application overview

Course Registration Service uses Java 21 Spring Web MVC REST API and manages enrollment in a single course offering. Eligible learners enroll if seats are available; otherwise learners join a FIFO waitlist with their eligibility status retained. Ineligible learners are waitlisted even when seats are open and are enrolled only after becoming eligible and a seat is available. When a seat opens or a waitlisted learner becomes eligible, the earliest eligible waitlisted learner is promoted. The application stores state in memory and is intended as a focused workflow demonstration rather than a production registration system.

## Prerequisites and setup

- JDK 21
- Maven 3.9 or later
- `JAVA_HOME` set to the JDK installation

Build the project:

```shell
mvn clean install
```

Start the application:

```shell
mvn spring-boot:run
```

The API listens at `http://localhost:8080`.

## Configuration

Offering capacity is set in `src/main/resources/application.properties`:

```properties
course-offering.capacity=2
```

Override it at runtime with the `COURSE_OFFERING_CAPACITY` environment variable or Spring Boot's standard external configuration. Capacity must be positive.

## Assumptions and behavior

- There is one offering, one running application instance, and no persistence; all state is lost on restart.
- Learner IDs are opaque, case-sensitive strings and cannot be blank.
- The caller supplies `eligibilityStatus` (`ELIGIBLE` or `INELIGIBLE`) for demonstration purposes. A production system should determine eligibility from a trusted source.
- Eligible learners enroll immediately when there is an available seat. Ineligible learners always join the FIFO waitlist, including when seats are open.
- Re-enrolling a waitlisted learner updates their eligibility status without changing their queue position. If they become eligible while a seat is open, eligible waitlisted learners are promoted in FIFO order immediately.
- After a drop, an ineligible waiter remains queued while the service searches for the earliest eligible waiter.
- Synchronization protects service operations only within one JVM; it does not coordinate multiple application instances.

## REST API

All endpoints are relative to `/api/course-offering`.

| Method and path | Input | Successful output |
|---|---|---|
| `GET /api/course-offering` | None | `200 OK` with capacity, available seats, enrolled learners, and waitlisted learners |
| `POST /api/course-offering/enrollments` | JSON body, e.g. `{"learnerId":"learner-1","eligibilityStatus":"ELIGIBLE"}` | `201 Created` when enrolled; `202 Accepted` when waitlisted. Body includes the result and offering state. |
| `DELETE /api/course-offering/enrollments/{learnerId}` | Learner ID in path | `200 OK` with updated offering state after drop/promotion |

`eligibilityStatus` accepts `ELIGIBLE` or `INELIGIBLE`. Error responses include `400 Bad Request` for invalid input, `409 Conflict` when a learner is already enrolled or remains waitlisted after an eligibility update, and `404 Not Found` when the learner is not enrolled. An ineligible learner is accepted onto the waitlist with `202 Accepted`, even if a seat is available. Malformed JSON is rejected by Spring MVC with `400 Bad Request`.

## Deliverables

- Java 21 Maven application with the REST controller, service, and response mapper.
- In-memory enrollment, drop, waitlist, and FIFO promotion behavior.
- Service, mapper, and REST controller tests, including concurrency and request-validation cases.
- `DESIGN.md` with the design specification and scenario table.
- `AI-USE.md` documenting AI assistance and implementation decisions.

## Possible extensions

Not included in this prototype: trusted prerequisite lookup, durable storage and cross-instance concurrency, authentication/authorization, consistent structured errors for framework-level request failures, and generated API documentation.
