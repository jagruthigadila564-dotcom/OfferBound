package com.offerbound.backend.controller;

import com.offerbound.backend.dto.TailoredResumeRequest;
import com.offerbound.backend.dto.TailoredResumeResponse;
import com.offerbound.backend.service.ResumeOwnershipService;
import com.offerbound.backend.service.TailoredResumeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/resume")
public class TailoredResumeController {
    private final TailoredResumeService tailoredResumeService;
    private final ResumeOwnershipService ownershipService;

    public TailoredResumeController(TailoredResumeService tailoredResumeService, ResumeOwnershipService ownershipService) {
        this.tailoredResumeService = tailoredResumeService;
        this.ownershipService = ownershipService;
    }

    @PostMapping("/tailor")
    public ResponseEntity<TailoredResumeResponse> tailorResume(
            @RequestBody TailoredResumeRequest request,
            Authentication authentication
    ) {
        ownershipService.requireOwnedResume(request.getResumeId(), authentication.getName());
        TailoredResumeResponse response = tailoredResumeService.tailorResume(
                request.getResumeId(), request.getJobDescription()
        );
        return ResponseEntity.ok(response);
    }
}