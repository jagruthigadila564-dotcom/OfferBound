package com.offerbound.backend.controller;

import com.offerbound.backend.dto.ResumeResponse;
import com.offerbound.backend.dto.ResumeTextResponse;
import com.offerbound.backend.service.ResumeOwnershipService;
import com.offerbound.backend.service.ResumeParserService;
import com.offerbound.backend.service.ResumeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/resume")
public class ResumeController {
    private final ResumeService resumeService;
    private final ResumeParserService resumeParserService;
    private final ResumeOwnershipService ownershipService;

    public ResumeController(
            ResumeService resumeService,
            ResumeParserService resumeParserService,
            ResumeOwnershipService ownershipService
    ) {
        this.resumeService = resumeService;
        this.resumeParserService = resumeParserService;
        this.ownershipService = ownershipService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResumeResponse uploadResume(
            @RequestParam(value = "userId", required = false) Long ignoredClientUserId,
            @RequestParam("file") MultipartFile file,
            Authentication authentication
    ) throws IOException {
        // Derive the owner from the validated JWT, never from a client-supplied ID.
        Long ownerId = ownershipService.requireCurrentUserId(authentication.getName());
        return resumeService.uploadResume(ownerId, file);
    }

    @GetMapping("/{resumeId}/extract")
    public ResumeTextResponse extractResumeText(
            @PathVariable Long resumeId,
            Authentication authentication
    ) throws IOException {
        ownershipService.requireOwnedResume(resumeId, authentication.getName());
        return resumeParserService.extractResumeText(resumeId);
    }

    @GetMapping("/user/{userId}")
    public List<ResumeResponse> getUserResumes(
            @PathVariable Long userId,
            Authentication authentication
    ) {
        Long ownerId = ownershipService.requireCurrentUserId(authentication.getName());
        if (!ownerId.equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }
        return resumeService.getUserResumes(ownerId);
    }

    @DeleteMapping("/{resumeId}")
    public String deleteResume(
            @PathVariable Long resumeId,
            Authentication authentication
    ) throws IOException {
        ownershipService.requireOwnedResume(resumeId, authentication.getName());
        return resumeService.deleteResume(resumeId);
    }
}