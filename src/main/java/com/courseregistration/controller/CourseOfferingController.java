package com.courseregistration.controller;

import com.courseregistration.dto.EnrollmentRequest;
import com.courseregistration.mapper.CourseOfferingResponseMapper;
import com.courseregistration.service.CourseOfferingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/course-offering")
public class CourseOfferingController {
    private final CourseOfferingService courseOfferingService;
    private final CourseOfferingResponseMapper responseMapper;

    public CourseOfferingController(
            CourseOfferingService courseOfferingService,
            CourseOfferingResponseMapper responseMapper) {
        this.courseOfferingService = courseOfferingService;
        this.responseMapper = responseMapper;
    }

    @GetMapping
    public CourseOfferingService.CourseOfferingSnapshot getOffering() {
        return courseOfferingService.snapshot();
    }

    @PostMapping("/enrollments")
    public ResponseEntity<?> enroll(@RequestBody(required = false) EnrollmentRequest request) {
        String learnerId = request == null ? null : request.learnerId();
        var result = request == null
                ? courseOfferingService.enroll(null, null)
                : courseOfferingService.enroll(learnerId, request.eligibilityStatus());
        return responseMapper.enrollmentResponse(
                learnerId, result, courseOfferingService.snapshot());
    }

    @DeleteMapping("/enrollments/{learnerId}")
    public ResponseEntity<?> drop(@PathVariable String learnerId) {
        return responseMapper.dropResponse(
                courseOfferingService.drop(learnerId), courseOfferingService.snapshot());
    }
}
