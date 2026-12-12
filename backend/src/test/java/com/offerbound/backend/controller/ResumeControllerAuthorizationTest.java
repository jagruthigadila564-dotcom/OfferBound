package com.offerbound.backend.controller;

import com.offerbound.backend.service.ResumeOwnershipService;
import com.offerbound.backend.service.ResumeParserService;
import com.offerbound.backend.service.ResumeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResumeControllerAuthorizationTest {
    @Mock private ResumeService resumeService;
    @Mock private ResumeParserService resumeParserService;
    @Mock private ResumeOwnershipService ownershipService;
    @Mock private Authentication authentication;

    private ResumeController controller;

    @BeforeEach
    void setUp() {
        controller = new ResumeController(resumeService, resumeParserService, ownershipService);
        when(authentication.getName()).thenReturn("attacker@example.com");
    }

    @Test
    void foreignResumeCannotBeExtracted() throws Exception {
        when(ownershipService.requireOwnedResume(91L, "attacker@example.com"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));

        assertThrows(ResponseStatusException.class,
                () -> controller.extractResumeText(91L, authentication));

        verifyNoInteractions(resumeParserService);
    }

    @Test
    void foreignResumeCannotBeDeleted() throws Exception {
        when(ownershipService.requireOwnedResume(91L, "attacker@example.com"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));

        assertThrows(ResponseStatusException.class,
                () -> controller.deleteResume(91L, authentication));

        verifyNoInteractions(resumeService);
    }

    @Test
    void userCannotListAnotherUsersResumes() {
        when(ownershipService.requireCurrentUserId("attacker@example.com")).thenReturn(12L);

        assertThrows(ResponseStatusException.class,
                () -> controller.getUserResumes(34L, authentication));

        verify(resumeService, never()).getUserResumes(anyLong());
    }
}
