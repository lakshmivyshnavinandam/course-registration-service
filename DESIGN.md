# Design specification

## Boundary

The Spring MVC controller is a thin REST boundary that delegates to `CourseOfferingService` and `CourseOfferingResponseMapper` in the standalone `mapper` package. The mapper owns conversion from service outcomes to HTTP status codes and response DTOs, keeping HTTP concerns out of the service and status mapping out of the controller. The service owns one offering's in-memory state. Request and response records are in `dto`; top-level enums are in `constants`.

## REST endpoints

All endpoints are relative to `/api/course-offering` and use JSON where a request body is required.

### Get offering state

`GET /api/course-offering`

No request body. Returns `200 OK`:

```json
{
  "capacity": 2,
  "availableSeats": 1,
  "enrolledLearners": ["learner-1"],
  "waitlistedLearners": [
    {"learnerId": "learner-2", "eligibilityStatus": "INELIGIBLE"}
  ]
}
```

### Enroll or update a waitlist entry

`POST /api/course-offering/enrollments`

Requires a non-blank `learnerId` and `eligibilityStatus` of `ELIGIBLE` or `INELIGIBLE`:

```json
{
  "learnerId": "learner-2",
  "eligibilityStatus": "ELIGIBLE"
}
```

Successful responses (`201 Created` for `ENROLLED`; `202 Accepted` for `WAITLISTED`) return:

```json
{
  "learnerId": "learner-2",
  "result": "ENROLLED",
  "offering": {
    "capacity": 2,
    "availableSeats": 1,
    "enrolledLearners": ["learner-1", "learner-2"],
    "waitlistedLearners": []
  }
}
```

Other results return an error body with `code` and `message`: `409 Conflict` for `ALREADY_ENROLLED` or `ALREADY_WAITLISTED` (the latter updates the stored eligibility status but the learner remains queued); and `400 Bad Request` for `INVALID_REQUEST`. If an eligibility update makes a waitlisted learner eligible and an open seat is available, they are promoted and receive `201 Created`.

### Drop an enrollment

`DELETE /api/course-offering/enrollments/{learnerId}`

No request body. On success, returns `200 OK` with the updated offering snapshot, including any promoted learner. Returns `404 Not Found` with `NOT_ENROLLED` when the learner is not enrolled, or `400 Bad Request` with `INVALID_REQUEST` for a blank ID. Error responses use:

```json
{"code": "NOT_ENROLLED", "message": "Learner is not enrolled in this offering"}
```

Malformed JSON is rejected by Spring MVC with `400 Bad Request`; it is not produced by the service-result mapper.

## State and invariants

Enrolled IDs are stored in a `LinkedHashSet`; waitlisted learners are stored in an `ArrayDeque` of entries containing learner ID and current eligibility status.

- Capacity is positive; enrolled count never exceeds capacity.
- Learner IDs must be non-null and non-blank.
- A learner can appear only once across enrollment and waitlist.
- With an open seat, a new learner marked `ELIGIBLE` enrolls (`ENROLLED`); a new learner marked `INELIGIBLE` joins the FIFO waitlist (`WAITLISTED`) without occupying the seat.
- At full capacity, a new learner joins the FIFO waitlist (`WAITLISTED`) whether their status is `ELIGIBLE` or `INELIGIBLE`; their eligibility status is stored with their queue entry.
- Re-enrolling an enrolled learner returns `ALREADY_ENROLLED` without changing enrollment state, regardless of the supplied eligibility status.
- Re-enrolling a waitlisted learner updates their stored eligibility status, including from `ELIGIBLE` to `INELIGIBLE` or vice versa, without changing their queue position.
- After a waitlisted learner becomes `ELIGIBLE`, immediately fill any open seats by promoting the earliest eligible waitlisted learners in FIFO order. Return `ENROLLED` if the request's learner is promoted; otherwise return `ALREADY_WAITLISTED`.
- Whenever a seat opens, skip but retain `INELIGIBLE` waiters while promoting the earliest `ELIGIBLE` waiter. An open seat may remain while all waitlisted learners are ineligible; a new eligible learner may enroll directly.
- A learner not currently enrolled cannot be dropped; this returns `NOT_ENROLLED` and leaves state unchanged. Invalid IDs or missing eligibility status return `INVALID_REQUEST` without state changes.

## Promotion policy

When an enrolled learner drops, fill open seats by repeatedly scanning the waitlist from oldest to newest and promoting the first learner whose stored eligibility status is `ELIGIBLE`. Remove each promoted learner from the queue and add them to enrollment. Keep every `INELIGIBLE` learner queued and preserve the relative order of all remaining entries. The same promotion rule runs when a waitlisted learner's status changes to `ELIGIBLE`; if an open seat is available, promotion occurs immediately. If no eligible waiter exists, seats remain open and ineligible waiters remain queued. A new eligible learner may enroll directly into an open seat.

## Scenario outcomes

Notation: `1/1` means one enrolled learner out of capacity one; `0/1` means zero enrolled out of capacity one. Waitlist entries are shown as `learner:status`, where status is `ELIGIBLE` or `INELIGIBLE`. “Unchanged” means enrollment and waitlist state remain as they were before the action.

| Rule | Input state | Action | Resulting state | Return status |
|---|---|---|---|---|
| Eligibility at enroll | `0/1`, waitlist `[]` | `enroll(A, ELIGIBLE)` | enrolled `{A}`, waitlist `[]` | `ENROLLED` |
| Eligibility at enroll | `0/1`, waitlist `[]` | `enroll(A, INELIGIBLE)` | enrolled `{}`, waitlist `[A:INELIGIBLE]` | `WAITLISTED` |
| Full offering | `1/1`, enrolled `{A}` | `enroll(B, ELIGIBLE)` | enrolled `{A}`, waitlist `[B:ELIGIBLE]` | `WAITLISTED` |
| Full offering | `1/1`, enrolled `{A}` | `enroll(B, INELIGIBLE)` | enrolled `{A}`, waitlist `[B:INELIGIBLE]` | `WAITLISTED` |
| Enroll once | enrolled `{A}` | `enroll(A, ELIGIBLE or INELIGIBLE)` | unchanged | `ALREADY_ENROLLED` |
| Update stored value, full offering | enrolled `{A}`, waitlist `[B:INELIGIBLE]` | `enroll(B, ELIGIBLE)` | enrolled `{A}`, waitlist `[B:ELIGIBLE]` | `ALREADY_WAITLISTED` |
| Update stored value | enrolled `{A}`, waitlist `[B:ELIGIBLE, C:ELIGIBLE]` | `enroll(B, INELIGIBLE)` | enrolled `{A}`, waitlist `[B:INELIGIBLE, C:ELIGIBLE]` | `ALREADY_WAITLISTED` |
| Same stored value, full offering | enrolled `{A}`, waitlist `[B:ELIGIBLE]` | `enroll(B, ELIGIBLE)` | unchanged | `ALREADY_WAITLISTED` |
| Updated value, then drop | enrolled `{A}`, waitlist `[B:INELIGIBLE, C:ELIGIBLE]` | `drop(A)` | enrolled `{C}`, waitlist `[B:INELIGIBLE]` | `DROPPED`, promote `C` |
| Stored eligibility | `1/1`, enrolled `{A}`, waitlist `[B:ELIGIBLE]` | `drop(A)` | enrolled `{B}`, waitlist `[]` | `DROPPED`, promote `B` |
| Retain head | `1/1`, enrolled `{A}`, waitlist `[B:INELIGIBLE]` | `drop(A)` | enrolled `{}`, waitlist `[B:INELIGIBLE]` | `DROPPED`, promote nobody |
| Open seat, new learner | `0/1`, waitlist `[B:INELIGIBLE]` | `enroll(C, ELIGIBLE)` | enrolled `{C}`, waitlist `[B:INELIGIBLE]` | `ENROLLED` |
| Open seat, new ineligible learner | `0/1`, waitlist `[]` | `enroll(D, INELIGIBLE)` | enrolled `{}`, waitlist `[D:INELIGIBLE]` | `WAITLISTED` |
| Open seat, queued learner becomes eligible | `0/1`, waitlist `[B:INELIGIBLE]` | `enroll(B, ELIGIBLE)` | enrolled `{B}`, waitlist `[]` | `ENROLLED` |
| Seat opens with ineligible waiter | `1/1`, enrolled `{A}`, waitlist `[B:INELIGIBLE]` | `drop(A)` | enrolled `{}`, waitlist `[B:INELIGIBLE]` | `DROPPED`, promote nobody |
| Eligible update while full | `1/1`, enrolled `{A}`, waitlist `[B:INELIGIBLE]` | `enroll(B, ELIGIBLE)` | enrolled `{A}`, waitlist `[B:ELIGIBLE]` | `ALREADY_WAITLISTED` |
| Repeated drop | A is not enrolled | `drop(A)` | unchanged | `NOT_ENROLLED` |
| Repeated drop | enrolled `{A}`, waitlist `[B:ELIGIBLE]` | `drop(B)` | unchanged | `NOT_ENROLLED` |

## Concurrency and limitations

Service operations are synchronized so concurrent enrollment calls in one JVM cannot exceed capacity or register a learner twice. State is lost on restart and is not shared across instances. A production deployment needs durable shared storage and transaction/locking semantics. The API accepts eligibility status from callers only as a prototype convenience; production must use a trusted source.

Tests exercise concurrent distinct enrollments and simultaneous requests for the same learner. They also cover waitlisting an ineligible learner despite open capacity and immediately enrolling a queued learner when they become eligible and capacity is available. MVC validation tests cover an absent request body, missing eligibility status, and malformed JSON.
