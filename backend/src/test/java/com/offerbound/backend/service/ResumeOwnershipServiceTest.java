package com.offerbound.backend.service;

import com.offerbound.backend.entity.User;
import com.offerbound.backend.repository.ResumeRepository;
import com.offerbound.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResumeOwnershipServiceTest {
    @Mock
    private ResumeRepository resumeRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ResumeOwnershipService ownershipService;

    @Test
    void resolvesCurrentUserFromAuthenticatedEmail() {
        User user = new User();
        user.setId(42L);
        user.setEmail("owner@example.com");
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));

        assertEquals(42L, ownershipService.requireCurrentUserId("owner@example.com"));
    }

    @Test
    void rejectsMissingAuthenticatedUser() {
        assertThrows(AccessDeniedException.class,
                () -> ownershipService.requireCurrentUserId("missing@example.com"));
    }

    @Test
    void allowsResumeOwnedByAuthenticatedUser() {
        when(resumeRepository.existsByIdAndUser_Email(7L, "owner@example.com")).thenReturn(true);

        assertDoesNotThrow(() -> ownershipService.requireOwnedResume(7L, "owner@example.com"));
    }

    @Test
    void hidesResumeWhenItBelongsToAnotherUser() {
        when(resumeRepository.existsByIdAndUser_Email(7L, "intruder@example.com")).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> ownershipService.requireOwnedResume(7L, "intruder@example.com")
        );

        assertEquals(404, exception.getStatusCode().value());
    }

    @Test
    void rejectsNullResumeId() {
        assertThrows(AccessDeniedException.class,
                () -> ownershipService.requireOwnedResume(null, "owner@example.com"));
        verifyNoInteractions(resumeRepository);
    }
}
