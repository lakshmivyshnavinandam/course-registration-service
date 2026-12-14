package com.courseregistration.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CourseOfferingControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void exposesEnrollmentWaitlistPromotionDropAndOfferingState() throws Exception {
        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"api-learner-1\",\"eligibilityStatus\":\"ELIGIBLE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result").value("ENROLLED"));

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"api-learner-2\",\"eligibilityStatus\":\"ELIGIBLE\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"api-learner-3\",\"eligibilityStatus\":\"ELIGIBLE\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.offering.waitlistedLearners[0].learnerId")
                        .value("api-learner-3"));

        mockMvc.perform(delete("/api/course-offering/enrollments/api-learner-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolledLearners[1]").value("api-learner-3"))
                .andExpect(jsonPath("$.waitlistedLearners").isEmpty());

        mockMvc.perform(get("/api/course-offering"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableSeats").value(0));

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"api-learner-2\",\"eligibilityStatus\":\"ELIGIBLE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_ENROLLED"));

        mockMvc.perform(delete("/api/course-offering/enrollments/unknown-learner"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_ENROLLED"));

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\" \",\"eligibilityStatus\":\"ELIGIBLE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void reportsTableSpecificDuplicateStatusesAndUpdatesWaitlistState() throws Exception {
        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"duplicate-a\",\"eligibilityStatus\":\"ELIGIBLE\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"duplicate-full\",\"eligibilityStatus\":\"ELIGIBLE\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"duplicate-a\",\"eligibilityStatus\":\"INELIGIBLE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_ENROLLED"));

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"duplicate-b\",\"eligibilityStatus\":\"INELIGIBLE\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.offering.waitlistedLearners[0].eligibilityStatus")
                        .value("INELIGIBLE"));

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"duplicate-b\",\"eligibilityStatus\":\"ELIGIBLE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_WAITLISTED"));

        mockMvc.perform(get("/api/course-offering"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.waitlistedLearners[0].eligibilityStatus").value("ELIGIBLE"));
    }

    @Test
    void waitlistsIneligibleLearnerWithAnOpenSeatAndEnrollsAfterEligibilityUpdate()
            throws Exception {
        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"eligible-seat-holder\",\"eligibilityStatus\":\"ELIGIBLE\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"eligibility-pending\",\"eligibilityStatus\":\"INELIGIBLE\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.result").value("WAITLISTED"))
                .andExpect(jsonPath("$.offering.availableSeats").value(1))
                .andExpect(jsonPath("$.offering.waitlistedLearners[0].eligibilityStatus")
                        .value("INELIGIBLE"));

        mockMvc.perform(delete(
                        "/api/course-offering/enrollments/eligible-seat-holder"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableSeats").value(2))
                .andExpect(jsonPath("$.waitlistedLearners[0].eligibilityStatus")
                        .value("INELIGIBLE"));

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"eligibility-pending\",\"eligibilityStatus\":\"ELIGIBLE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result").value("ENROLLED"))
                .andExpect(jsonPath("$.offering.enrolledLearners[0]")
                        .value("eligibility-pending"))
                .andExpect(jsonPath("$.offering.waitlistedLearners").isEmpty());
    }

    @Test
    void rejectsMissingBodyMissingEligibilityAndMalformedJson() throws Exception {
        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":\"missing-eligibility\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        mockMvc.perform(post("/api/course-offering/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"learnerId\":"))
                .andExpect(status().isBadRequest());
    }
}
