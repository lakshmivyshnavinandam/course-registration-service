package com.courseregistration.dto;

import com.courseregistration.constants.EnrollmentStatus;
import com.courseregistration.service.CourseOfferingService.CourseOfferingSnapshot;

public record EnrollmentResponse(
        String learnerId,
        EnrollmentStatus result,
        CourseOfferingSnapshot offering) {
}
