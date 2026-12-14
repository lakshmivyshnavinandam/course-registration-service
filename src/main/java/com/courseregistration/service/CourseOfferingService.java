package com.courseregistration.service;

import com.courseregistration.constants.DropResult;
import com.courseregistration.constants.EnrollmentStatus;
import com.courseregistration.constants.EligibilityStatus;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class CourseOfferingService {
    private final int capacity;
    private final Set<String> enrolledLearners = new LinkedHashSet<>();
    private final Deque<WaitlistEntry> waitlist = new ArrayDeque<>();

    public CourseOfferingService(@Value("${course-offering.capacity:2}") int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        this.capacity = capacity;
    }

    public synchronized EnrollmentStatus enroll(
            String learnerId, EligibilityStatus eligibilityStatus) {
        if (isInvalidLearnerId(learnerId) || eligibilityStatus == null) {
            return EnrollmentStatus.INVALID_REQUEST;
        }
        if (enrolledLearners.contains(learnerId)) {
            return EnrollmentStatus.ALREADY_ENROLLED;
        }

        WaitlistEntry existingEntry = findWaitlistEntry(learnerId);
        if (existingEntry != null) {
            existingEntry.updateEligibilityStatus(eligibilityStatus);
            promoteEligibleWaitlistedLearners();
            if (enrolledLearners.contains(learnerId)) {
                return EnrollmentStatus.ENROLLED;
            }
            return EnrollmentStatus.ALREADY_WAITLISTED;
        }

        if (enrolledLearners.size() < capacity) {
            if (eligibilityStatus == EligibilityStatus.INELIGIBLE) {
                waitlist.addLast(new WaitlistEntry(learnerId, eligibilityStatus));
                return EnrollmentStatus.WAITLISTED;
            }
            enrolledLearners.add(learnerId);
            return EnrollmentStatus.ENROLLED;
        }

        waitlist.addLast(new WaitlistEntry(learnerId, eligibilityStatus));
        return EnrollmentStatus.WAITLISTED;
    }

    public synchronized DropResult drop(String learnerId) {
        if (isInvalidLearnerId(learnerId)) {
            return DropResult.INVALID_REQUEST;
        }
        if (!enrolledLearners.contains(learnerId)) {
            return DropResult.NOT_ENROLLED;
        }

        enrolledLearners.remove(learnerId);
        promoteEligibleWaitlistedLearners();
        return DropResult.DROPPED;
    }

    public synchronized CourseOfferingSnapshot snapshot() {
        return new CourseOfferingSnapshot(
                capacity,
                capacity - enrolledLearners.size(),
                List.copyOf(enrolledLearners),
                waitlist.stream()
                        .map(entry -> new WaitlistLearner(
                                entry.learnerId(), entry.eligibilityStatus()))
                        .toList());
    }

    private void promoteEligibleWaitlistedLearners() {
        while (enrolledLearners.size() < capacity) {
            WaitlistEntry learnerToPromote = firstEligibleWaitlistedLearner();
            if (learnerToPromote == null) {
                return;
            }
            waitlist.remove(learnerToPromote);
            enrolledLearners.add(learnerToPromote.learnerId());
        }
    }

    private WaitlistEntry findWaitlistEntry(String learnerId) {
        for (WaitlistEntry entry : waitlist) {
            if (entry.learnerId().equals(learnerId)) {
                return entry;
            }
        }
        return null;
    }

    private WaitlistEntry firstEligibleWaitlistedLearner() {
        for (WaitlistEntry entry : waitlist) {
            if (entry.eligibilityStatus() == EligibilityStatus.ELIGIBLE) {
                return entry;
            }
        }
        return null;
    }

    private static boolean isInvalidLearnerId(String learnerId) {
        return learnerId == null || learnerId.isBlank();
    }

    public record CourseOfferingSnapshot(
            int capacity,
            int availableSeats,
            List<String> enrolledLearners,
            List<WaitlistLearner> waitlistedLearners) {
    }

    public record WaitlistLearner(String learnerId, EligibilityStatus eligibilityStatus) {
    }

    private static final class WaitlistEntry {
        private final String learnerId;
        private EligibilityStatus eligibilityStatus;

        private WaitlistEntry(String learnerId, EligibilityStatus eligibilityStatus) {
            this.learnerId = Objects.requireNonNull(learnerId);
            this.eligibilityStatus = Objects.requireNonNull(eligibilityStatus);
        }

        private String learnerId() {
            return learnerId;
        }

        private EligibilityStatus eligibilityStatus() {
            return eligibilityStatus;
        }

        private void updateEligibilityStatus(EligibilityStatus eligibilityStatus) {
            this.eligibilityStatus = eligibilityStatus;
        }
    }
}
