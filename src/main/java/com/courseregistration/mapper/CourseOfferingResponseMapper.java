package com.courseregistration.mapper;

import com.courseregistration.constants.DropResult;
import com.courseregistration.constants.EnrollmentStatus;
import com.courseregistration.dto.ApiError;
import com.courseregistration.dto.EnrollmentResponse;
import com.courseregistration.service.CourseOfferingService.CourseOfferingSnapshot;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@Component
public class CourseOfferingResponseMapper {
    public ResponseEntity<?> enrollmentResponse(
            String learnerId,
            EnrollmentStatus result,
            CourseOfferingSnapshot offering) {
        return switch (result) {
            case ENROLLED -> enrollment(HttpStatus.CREATED, learnerId, result, offering);
            case WAITLISTED -> enrollment(HttpStatus.ACCEPTED, learnerId, result, offering);
            case ALREADY_ENROLLED -> error(
                    HttpStatus.CONFLICT, result.name(), "Learner is already enrolled");
            case ALREADY_WAITLISTED -> error(
                    HttpStatus.CONFLICT, result.name(),
                    "Learner is already waitlisted; eligibility status was updated");
            case INVALID_REQUEST -> error(
                    HttpStatus.BAD_REQUEST, result.name(),
                    "A non-blank learnerId and eligibilityStatus are required");
        };
    }

    public ResponseEntity<?> dropResponse(
            DropResult result, CourseOfferingSnapshot offering) {
        return switch (result) {
            case DROPPED -> ResponseEntity.ok(offering);
            case NOT_ENROLLED -> error(
                    HttpStatus.NOT_FOUND, result.name(),
                    "Learner is not enrolled in this offering");
            case INVALID_REQUEST -> error(
                    HttpStatus.BAD_REQUEST, result.name(),
                    "A non-blank learnerId is required");
        };
    }

    private static ResponseEntity<EnrollmentResponse> enrollment(
            HttpStatus status,
            String learnerId,
            EnrollmentStatus result,
            CourseOfferingSnapshot offering) {
        return ResponseEntity.status(status)
                .body(new EnrollmentResponse(learnerId, result, offering));
    }

    private static ResponseEntity<ApiError> error(
            HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiError(code, message));
    }
}
