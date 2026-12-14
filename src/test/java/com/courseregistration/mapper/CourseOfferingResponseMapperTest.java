package com.courseregistration.mapper;

import static com.courseregistration.constants.DropResult.DROPPED;
import static com.courseregistration.constants.DropResult.NOT_ENROLLED;
import static com.courseregistration.constants.EnrollmentStatus.ALREADY_ENROLLED;
import static com.courseregistration.constants.EnrollmentStatus.ALREADY_WAITLISTED;
import static com.courseregistration.constants.EnrollmentStatus.ENROLLED;
import static com.courseregistration.constants.EnrollmentStatus.INVALID_REQUEST;
import static com.courseregistration.constants.EnrollmentStatus.WAITLISTED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import com.courseregistration.dto.ApiError;
import com.courseregistration.dto.EnrollmentResponse;
import com.courseregistration.service.CourseOfferingService.CourseOfferingSnapshot;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class CourseOfferingResponseMapperTest {
    private final CourseOfferingResponseMapper mapper = new CourseOfferingResponseMapper();
    private final CourseOfferingSnapshot offering =
            new CourseOfferingSnapshot(2, 1, List.of("learner-1"), List.of());

    @Test
    void mapsSuccessfulEnrollmentAndWaitlistResults() {
        ResponseEntity<?> enrolled = mapper.enrollmentResponse("learner-2", ENROLLED, offering);
        assertEquals(HttpStatus.CREATED, enrolled.getStatusCode());
        EnrollmentResponse enrolledBody = assertInstanceOf(EnrollmentResponse.class, enrolled.getBody());
        assertEquals("learner-2", enrolledBody.learnerId());
        assertEquals(ENROLLED, enrolledBody.result());
        assertEquals(offering, enrolledBody.offering());

        ResponseEntity<?> waitlisted = mapper.enrollmentResponse("learner-2", WAITLISTED, offering);
        assertEquals(HttpStatus.ACCEPTED, waitlisted.getStatusCode());
        EnrollmentResponse waitlistedBody =
                assertInstanceOf(EnrollmentResponse.class, waitlisted.getBody());
        assertEquals(WAITLISTED, waitlistedBody.result());
        assertEquals(offering, waitlistedBody.offering());
    }

    @Test
    void mapsEnrollmentFailuresToExpectedHttpErrors() {
        assertError(ALREADY_ENROLLED, HttpStatus.CONFLICT, "Learner is already enrolled");
        assertError(
                ALREADY_WAITLISTED,
                HttpStatus.CONFLICT,
                "Learner is already waitlisted; eligibility status was updated");
        assertError(
                INVALID_REQUEST,
                HttpStatus.BAD_REQUEST,
                "A non-blank learnerId and eligibilityStatus are required");
    }

    @Test
    void mapsSuccessfulDropToOfferingSnapshot() {
        ResponseEntity<?> response = mapper.dropResponse(DROPPED, offering);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(offering, response.getBody());
    }

    @Test
    void mapsDropFailuresToExpectedHttpErrors() {
        assertDropError(
                NOT_ENROLLED,
                HttpStatus.NOT_FOUND,
                "Learner is not enrolled in this offering");
        assertDropError(
                com.courseregistration.constants.DropResult.INVALID_REQUEST,
                HttpStatus.BAD_REQUEST,
                "A non-blank learnerId is required");
    }

    private void assertError(
            com.courseregistration.constants.EnrollmentStatus status,
            HttpStatus expectedStatus,
            String expectedMessage) {
        ResponseEntity<?> response = mapper.enrollmentResponse("learner-2", status, offering);

        assertEquals(expectedStatus, response.getStatusCode());
        ApiError body = assertInstanceOf(ApiError.class, response.getBody());
        assertEquals(status.name(), body.code());
        assertEquals(expectedMessage, body.message());
    }

    private void assertDropError(
            com.courseregistration.constants.DropResult result,
            HttpStatus expectedStatus,
            String expectedMessage) {
        ResponseEntity<?> response = mapper.dropResponse(result, offering);

        assertEquals(expectedStatus, response.getStatusCode());
        ApiError body = assertInstanceOf(ApiError.class, response.getBody());
        assertEquals(result.name(), body.code());
        assertEquals(expectedMessage, body.message());
    }
}
