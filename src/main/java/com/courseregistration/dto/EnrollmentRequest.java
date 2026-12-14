package com.courseregistration.dto;

import com.courseregistration.constants.EligibilityStatus;

public record EnrollmentRequest(String learnerId, EligibilityStatus eligibilityStatus) {
}
