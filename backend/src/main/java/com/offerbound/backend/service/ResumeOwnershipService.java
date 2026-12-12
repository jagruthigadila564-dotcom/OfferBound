package com.offerbound.backend.service;

import com.offerbound.backend.entity.User;
import com.offerbound.backend.repository.ResumeRepository;
import com.offerbound.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ResumeOwnershipService {
    private final ResumeRepository resumeRepository;
    private final UserRepository userRepository;

    public ResumeOwnershipService(
            ResumeRepository resumeRepository,
            UserRepository userRepository
    ) {
        this.resumeRepository = resumeRepository;
        this.userRepository = userRepository;
    }

    public Long requireCurrentUserId(String authenticatedEmail) {
        if (authenticatedEmail == null || authenticatedEmail.isBlank()) {
            throw new AccessDeniedException("Authentication is required");
        }
        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));
        return user.getId();
    }

    public void requireOwnedResume(Long resumeId, String authenticatedEmail) {
        if (resumeId == null || authenticatedEmail == null || authenticatedEmail.isBlank()) {
            throw new AccessDeniedException("Resume access is not authorized");
        }
        if (!resumeRepository.existsByIdAndUser_Email(resumeId, authenticatedEmail)) {
            // Return the same response for missing and foreign resumes to avoid ID enumeration.
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found");
        }
    }
}