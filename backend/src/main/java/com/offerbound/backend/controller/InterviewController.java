package com.offerbound.backend.controller;

import com.offerbound.backend.service.InterviewService;
import com.offerbound.backend.service.InterviewService.InterviewFeedbackResponse;
import com.offerbound.backend.service.InterviewService.InterviewQuestionsResponse;
import com.offerbound.backend.service.InterviewService.InterviewQA;
import com.offerbound.backend.service.ResumeOwnershipService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/interview")
public class InterviewController {
    private final InterviewService interviewService;
    private final ResumeOwnershipService ownershipService;

    public InterviewController(InterviewService interviewService, ResumeOwnershipService ownershipService) {
        this.interviewService = interviewService;
        this.ownershipService = ownershipService;
    }

    @PostMapping("/start")
    public ResponseEntity<InterviewQuestionsResponse> startInterview(
            @RequestBody StartInterviewRequest request,
            Authentication authentication
    ) {
        ownershipService.requireOwnedResume(request.resumeId(), authentication.getName());
        return ResponseEntity.ok(interviewService.generateQuestions(request.resumeId(), request.jobDescription()));
    }

    @PostMapping("/follow-up")
    public ResponseEntity<FollowUpResponse> getFollowUp(
            @RequestBody FollowUpRequest request,
            Authentication authentication
    ) {
        ownershipService.requireOwnedResume(request.resumeId(), authentication.getName());
        String question = interviewService.generateFollowUp(
                request.resumeId(), request.jobDescription(), request.question(),
                request.answer(), request.history()
        );
        return ResponseEntity.ok(new FollowUpResponse(question, question == null || question.isBlank()));
    }

    @PostMapping("/feedback")
    public ResponseEntity<InterviewFeedbackResponse> getFeedback(
            @RequestBody FeedbackRequest request,
            Authentication authentication
    ) {
        ownershipService.requireOwnedResume(request.resumeId(), authentication.getName());
        return ResponseEntity.ok(interviewService.generateFeedback(
                request.resumeId(), request.jobDescription(), request.transcript()
        ));
    }

    public record StartInterviewRequest(Long resumeId, String jobDescription) {}
    public record FollowUpRequest(Long resumeId, String jobDescription, String question, String answer, List<InterviewQA> history) {}
    public record FollowUpResponse(String question, boolean done) {}
    public record FeedbackRequest(Long resumeId, String jobDescription, List<InterviewQA> transcript) {}
}