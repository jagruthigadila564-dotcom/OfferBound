package com.offerbound.backend.controller;

import com.offerbound.backend.service.InterviewService;
import com.offerbound.backend.service.ResumeOwnershipService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InterviewControllerAuthorizationTest {
    @Mock private InterviewService interviewService;
    @Mock private ResumeOwnershipService ownershipService;
    @Mock private Authentication authentication;

    private InterviewController controller;

    @BeforeEach
    void setUp() {
        controller = new InterviewController(interviewService, ownershipService);
        when(authentication.getName()).thenReturn("attacker@example.com");
    }

    @Test
    void foreignResumeCannotStartInterview() {
        when(ownershipService.requireOwnedResume(91L, "attacker@example.com"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));

        assertThrows(ResponseStatusException.class, () -> controller.startInterview(
                new InterviewController.StartInterviewRequest(91L, "Backend developer"),
                authentication));

        verifyNoInteractions(interviewService);
    }

    @Test
    void foreignResumeCannotRequestFollowUp() {
        when(ownershipService.requireOwnedResume(91L, "attacker@example.com"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));

        assertThrows(ResponseStatusException.class, () -> controller.getFollowUp(
                new InterviewController.FollowUpRequest(91L, "Backend developer",
                        "Explain REST", "It is an API style", List.of()),
                authentication));

        verifyNoInteractions(interviewService);
    }

    @Test
    void foreignResumeCannotRequestFeedback() {
        when(ownershipService.requireOwnedResume(91L, "attacker@example.com"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));

        assertThrows(ResponseStatusException.class, () -> controller.getFeedback(
                new InterviewController.FeedbackRequest(91L, "Backend developer", List.of()),
                authentication));

        verifyNoInteractions(interviewService);
    }
}
