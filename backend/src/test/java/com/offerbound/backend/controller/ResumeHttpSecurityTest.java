package com.offerbound.backend.controller;

import com.offerbound.backend.security.JwtAuthenticationFilter;
import com.offerbound.backend.service.ResumeOwnershipService;
import com.offerbound.backend.service.ResumeParserService;
import com.offerbound.backend.service.ResumeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ResumeController.class)
@AutoConfigureMockMvc(addFilters = true)
@Import(com.offerbound.backend.config.SecurityConfig.class)
class ResumeHttpSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private ResumeService resumeService;

    @MockBean
    private ResumeParserService resumeParserService;

    @MockBean
    private ResumeOwnershipService ownershipService;

    @Test
    void resumeEndpointRejectsRequestsWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/resume/91/extract"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(ownershipService, resumeParserService);
    }

    @Test
    @WithMockUser(username = "attacker@example.com")
    void authenticatedUserCannotReadAnotherUsersResumeOverHttp() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"))
                .when(ownershipService)
                .requireOwnedResume(91L, "attacker@example.com");

        mockMvc.perform(get("/api/resume/91/extract"))
                .andExpect(status().isNotFound());

        verify(ownershipService).requireOwnedResume(91L, "attacker@example.com");
        verifyNoInteractions(resumeParserService);
    }
}
