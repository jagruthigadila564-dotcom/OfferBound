package com.offerbound.backend.controller;

import com.offerbound.backend.dto.AIAnalysisRequest;
import com.offerbound.backend.dto.AIAnalysisResponse;
import com.offerbound.backend.service.AIAnalysisService;
import com.offerbound.backend.service.ResumeOwnershipService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/analysis")
public class AIAnalysisController {
    private final AIAnalysisService aiAnalysisService;
    private final ResumeOwnershipService ownershipService;

    public AIAnalysisController(AIAnalysisService aiAnalysisService, ResumeOwnershipService ownershipService) {
        this.aiAnalysisService = aiAnalysisService;
        this.ownershipService = ownershipService;
    }

    @PostMapping("/analyze")
    public ResponseEntity<AIAnalysisResponse> analyzeResume(
            @RequestBody AIAnalysisRequest request,
            Authentication authentication
    ) {
        ownershipService.requireOwnedResume(request.getResumeId(), authentication.getName());
        AIAnalysisResponse response = aiAnalysisService.analyzeResume(
                request.getResumeId(), request.getJobDescription()
        );
        return ResponseEntity.ok(response);
    }
}