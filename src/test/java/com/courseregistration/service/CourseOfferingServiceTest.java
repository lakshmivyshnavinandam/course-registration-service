package com.courseregistration.service;

import static com.courseregistration.constants.DropResult.DROPPED;
import static com.courseregistration.constants.DropResult.NOT_ENROLLED;
import static com.courseregistration.constants.EnrollmentStatus.ALREADY_ENROLLED;
import static com.courseregistration.constants.EnrollmentStatus.ALREADY_WAITLISTED;
import static com.courseregistration.constants.EnrollmentStatus.ENROLLED;
import static com.courseregistration.constants.EnrollmentStatus.INVALID_REQUEST;
import static com.courseregistration.constants.EnrollmentStatus.WAITLISTED;
import static com.courseregistration.constants.EligibilityStatus.ELIGIBLE;
import static com.courseregistration.constants.EligibilityStatus.INELIGIBLE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.courseregistration.constants.DropResult;
import com.courseregistration.constants.EnrollmentStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class CourseOfferingServiceTest {
    @Test
    void enrollsEligibleLearnerWhenSeatIsAvailable() {
        CourseOfferingService offering = offering(1);

        assertEquals(ENROLLED, offering.enroll("A", ELIGIBLE));
        assertEquals(List.of("A"), offering.snapshot().enrolledLearners());
        assertEquals(0, offering.snapshot().availableSeats());
    }

    @Test
    void waitlistsIneligibleLearnerWhenSeatIsAvailable() {
        CourseOfferingService offering = offering(1);

        assertEquals(WAITLISTED, offering.enroll("A", INELIGIBLE));
        assertTrue(offering.snapshot().enrolledLearners().isEmpty());
        assertEquals(
                List.of(new CourseOfferingService.WaitlistLearner("A", INELIGIBLE)),
                offering.snapshot().waitlistedLearners());
        assertEquals(1, offering.snapshot().availableSeats());
    }

    @Test
    void queuesEligibleAndIneligibleLearnersWhenOfferingIsFull() {
        CourseOfferingService offering = offering(1);
        offering.enroll("A", ELIGIBLE);

        assertEquals(WAITLISTED, offering.enroll("B", ELIGIBLE));
        assertEquals(WAITLISTED, offering.enroll("C", INELIGIBLE));
        assertEquals(
                List.of(
                        new CourseOfferingService.WaitlistLearner("B", ELIGIBLE),
                        new CourseOfferingService.WaitlistLearner("C", INELIGIBLE)),
                offering.snapshot().waitlistedLearners());
    }

    @Test
    void distinguishesAlreadyEnrolledFromAlreadyWaitlisted() {
        CourseOfferingService offering = offering(1);
        offering.enroll("A", ELIGIBLE);
        offering.enroll("B", ELIGIBLE);

        assertEquals(ALREADY_ENROLLED, offering.enroll("A", INELIGIBLE));
        assertEquals(ALREADY_WAITLISTED, offering.enroll("B", ELIGIBLE));
        assertEquals(List.of("A"), offering.snapshot().enrolledLearners());
        assertEquals(1, offering.snapshot().waitlistedLearners().size());
    }

    @Test
    void updatesWaitlistedEligibilityStatusWithoutChangingQueuePosition() {
        CourseOfferingService offering = offering(1);
        offering.enroll("A", ELIGIBLE);
        offering.enroll("B", INELIGIBLE);
        offering.enroll("C", ELIGIBLE);

        assertEquals(ALREADY_WAITLISTED, offering.enroll("B", ELIGIBLE));
        assertEquals(
                List.of(
                        new CourseOfferingService.WaitlistLearner("B", ELIGIBLE),
                        new CourseOfferingService.WaitlistLearner("C", ELIGIBLE)),
                offering.snapshot().waitlistedLearners());

        assertEquals(ALREADY_WAITLISTED, offering.enroll("B", INELIGIBLE));
        assertEquals(ALREADY_WAITLISTED, offering.enroll("B", INELIGIBLE));
        assertEquals(
                List.of(
                        new CourseOfferingService.WaitlistLearner("B", INELIGIBLE),
                        new CourseOfferingService.WaitlistLearner("C", ELIGIBLE)),
                offering.snapshot().waitlistedLearners());
    }

    @Test
    void promotesEarliestCurrentlyEligibleWaiterAndRetainsIneligibleLearner() {
        CourseOfferingService offering = offering(1);
        offering.enroll("A", ELIGIBLE);
        offering.enroll("B", INELIGIBLE);
        offering.enroll("C", ELIGIBLE);

        assertEquals(DROPPED, offering.drop("A"));
        assertEquals(List.of("C"), offering.snapshot().enrolledLearners());
        assertEquals(
                List.of(new CourseOfferingService.WaitlistLearner("B", INELIGIBLE)),
                offering.snapshot().waitlistedLearners());

        assertEquals(ALREADY_WAITLISTED, offering.enroll("B", ELIGIBLE));
        assertEquals(DROPPED, offering.drop("C"));
        assertEquals(List.of("B"), offering.snapshot().enrolledLearners());
        assertTrue(offering.snapshot().waitlistedLearners().isEmpty());
    }

    @Test
    void enrollsWaitlistedLearnerWhenTheyBecomeEligibleAndSeatIsOpen() {
        CourseOfferingService offering = offering(1);
        offering.enroll("A", ELIGIBLE);
        offering.enroll("B", INELIGIBLE);
        assertEquals(DROPPED, offering.drop("A"));

        assertTrue(offering.snapshot().enrolledLearners().isEmpty());
        assertEquals(
                List.of(new CourseOfferingService.WaitlistLearner("B", INELIGIBLE)),
                offering.snapshot().waitlistedLearners());
        assertEquals(ENROLLED, offering.enroll("B", ELIGIBLE));
        assertEquals(List.of("B"), offering.snapshot().enrolledLearners());
        assertTrue(offering.snapshot().waitlistedLearners().isEmpty());
    }

    @Test
    void newEligibleLearnerUsesOpenSeatWithoutChangingExistingWaitlist() {
        CourseOfferingService offering = offering(1);
        offering.enroll("A", ELIGIBLE);
        offering.enroll("B", INELIGIBLE);
        offering.drop("A");

        assertEquals(ENROLLED, offering.enroll("C", ELIGIBLE));
        assertEquals(List.of("C"), offering.snapshot().enrolledLearners());
        assertEquals(
                List.of(new CourseOfferingService.WaitlistLearner("B", INELIGIBLE)),
                offering.snapshot().waitlistedLearners());
    }

    @Test
    void waitlistsNewIneligibleLearnerWithOpenSeat() {
        CourseOfferingService offering = offering(1);

        assertEquals(WAITLISTED, offering.enroll("D", INELIGIBLE));
        assertTrue(offering.snapshot().enrolledLearners().isEmpty());
        assertEquals(
                List.of(new CourseOfferingService.WaitlistLearner("D", INELIGIBLE)),
                offering.snapshot().waitlistedLearners());
    }

    @Test
    void waitlistedLearnerCannotDropAndRepeatedDropDoesNotChangeState() {
        CourseOfferingService offering = offering(1);
        offering.enroll("A", ELIGIBLE);
        offering.enroll("B", ELIGIBLE);

        assertEquals(NOT_ENROLLED, offering.drop("B"));
        assertEquals(DROPPED, offering.drop("A"));
        assertEquals(NOT_ENROLLED, offering.drop("A"));
        assertEquals(List.of("B"), offering.snapshot().enrolledLearners());
        assertTrue(offering.snapshot().waitlistedLearners().isEmpty());
    }

    @Test
    void invalidRequestsDoNotChangeState() {
        CourseOfferingService offering = offering(1);

        assertEquals(INVALID_REQUEST, offering.enroll(null, ELIGIBLE));
        assertEquals(INVALID_REQUEST, offering.enroll("A", null));
        assertEquals(INVALID_REQUEST, offering.enroll("", ELIGIBLE));
        assertEquals(DropResult.INVALID_REQUEST, offering.drop(null));
        assertEquals(DropResult.INVALID_REQUEST, offering.drop("  "));
        assertTrue(offering.snapshot().enrolledLearners().isEmpty());
        assertTrue(offering.snapshot().waitlistedLearners().isEmpty());
        assertEquals(1, offering.snapshot().availableSeats());
    }

    @Test
    void concurrentEnrollmentsNeverExceedCapacityOrDuplicateLearners() throws Exception {
        int capacity = 4;
        int requestCount = 40;
        CourseOfferingService offering = offering(capacity);
        ExecutorService executor = Executors.newFixedThreadPool(12);
        CountDownLatch ready = new CountDownLatch(12);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<EnrollmentStatus>> results = new ArrayList<>();
            for (int i = 0; i < requestCount; i++) {
                String learnerId = "concurrent-" + i;
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return offering.enroll(learnerId, ELIGIBLE);
                }));
            }

            ready.await();
            start.countDown();
            long enrolledResults = 0;
            long waitlistedResults = 0;
            for (Future<EnrollmentStatus> result : results) {
                EnrollmentStatus status = result.get();
                if (status == ENROLLED) {
                    enrolledResults++;
                } else if (status == WAITLISTED) {
                    waitlistedResults++;
                }
            }

            CourseOfferingService.CourseOfferingSnapshot snapshot = offering.snapshot();
            assertEquals(capacity, enrolledResults);
            assertEquals(requestCount - capacity, waitlistedResults);
            assertEquals(capacity, snapshot.enrolledLearners().size());
            assertEquals(requestCount - capacity, snapshot.waitlistedLearners().size());
            assertEquals(
                    requestCount,
                    snapshot.enrolledLearners().size() + snapshot.waitlistedLearners().size());
            assertEquals(
                    requestCount,
                    java.util.stream.Stream.concat(
                                    snapshot.enrolledLearners().stream(),
                                    snapshot.waitlistedLearners().stream()
                                            .map(CourseOfferingService.WaitlistLearner::learnerId))
                            .distinct()
                            .count());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void simultaneousDuplicateRequestsOnlyRegisterLearnerOnce() throws Exception {
        CourseOfferingService offering = offering(1);
        ExecutorService executor = Executors.newFixedThreadPool(8);
        CountDownLatch ready = new CountDownLatch(8);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<EnrollmentStatus>> results = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return offering.enroll("same-learner", ELIGIBLE);
                }));
            }

            ready.await();
            start.countDown();
            long enrolledResults = 0;
            long duplicateResults = 0;
            for (Future<EnrollmentStatus> result : results) {
                EnrollmentStatus status = result.get();
                if (status == ENROLLED) {
                    enrolledResults++;
                } else if (status == ALREADY_ENROLLED) {
                    duplicateResults++;
                }
            }

            assertEquals(1, enrolledResults);
            assertEquals(7, duplicateResults);
            assertEquals(List.of("same-learner"), offering.snapshot().enrolledLearners());
            assertTrue(offering.snapshot().waitlistedLearners().isEmpty());
        } finally {
            executor.shutdownNow();
        }
    }

    private static CourseOfferingService offering(int capacity) {
        return new CourseOfferingService(capacity);
    }
}
