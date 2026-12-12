package com.offerbound.backend.service;

import com.offerbound.backend.dto.LoginRequest;
import com.offerbound.backend.entity.User;
import com.offerbound.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceAuthenticationTest {
    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void missingAccountAndWrongPasswordReturnSameGenericError() {
        LoginRequest missingAccount = new LoginRequest();
        missingAccount.setEmail("missing@example.com");
        missingAccount.setPassword("not-the-password");
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        RuntimeException missing = assertThrows(RuntimeException.class,
                () -> userService.authenticateAndGetUser(missingAccount));

        User existing = new User();
        existing.setEmail("existing@example.com");
        existing.setPassword("stored-hash");
        when(userRepository.findByEmail("existing@example.com")).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("wrong-password", "stored-hash")).thenReturn(false);
        LoginRequest wrongPassword = new LoginRequest();
        wrongPassword.setEmail("existing@example.com");
        wrongPassword.setPassword("wrong-password");

        RuntimeException wrong = assertThrows(RuntimeException.class,
                () -> userService.authenticateAndGetUser(wrongPassword));

        assertEquals("Invalid email or password", missing.getMessage());
        assertEquals(missing.getMessage(), wrong.getMessage());
    }

    @Test
    void returnsUserWhenCredentialsAreValid() {
        User existing = new User();
        existing.setEmail("existing@example.com");
        existing.setPassword("stored-hash");
        when(userRepository.findByEmail("existing@example.com")).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("correct-password", "stored-hash")).thenReturn(true);
        LoginRequest request = new LoginRequest();
        request.setEmail("existing@example.com");
        request.setPassword("correct-password");

        assertSame(existing, userService.authenticateAndGetUser(request));
    }
}
