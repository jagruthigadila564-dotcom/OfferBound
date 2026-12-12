package com.offerbound.backend.controller;

import com.offerbound.backend.dto.AnalysisHistoryResponse;
import com.offerbound.backend.dto.AnalysisResponse;
import com.offerbound.backend.service.AnalysisService;
import com.offerbound.backend.service.ResumeOwnershipService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {
    private final AnalysisService analysisService;
    private final ResumeOwnershipService ownershipService;

    public AnalysisController(AnalysisService analysisService, ResumeOwnershipService ownershipService) {
        this.analysisService = analysisService;
        this.ownershipService = ownershipService;
    }

    @PostMapping
    public AnalysisResponse analyzeResume(
            @RequestParam("resume") MultipartFile resume,
            @RequestParam("jobDescription") String jobDescription
    ) throws IOException {
        return analysisService.analyzeResume(resume, jobDescription);
    }

    @GetMapping("/history/{resumeId}")
    public List<AnalysisHistoryResponse> getHistory(
            @PathVariable Long resumeId,
            Authentication authentication
    ) {
        ownershipService.requireOwnedResume(resumeId, authentication.getName());
        return analysisService.getAnalysisHistory(resumeId);
    }
}