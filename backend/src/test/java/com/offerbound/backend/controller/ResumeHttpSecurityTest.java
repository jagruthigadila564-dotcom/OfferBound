package com.offerbound.backend.controller;

import com.offerbound.backend.service.ResumeOwnershipService;
import com.offerbound.backend.service.ResumeParserService;
import com.offerbound.backend.service.ResumeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
class ResumeHttpSecurityTest {

    @Autowired
    private MockMvc mockMvc;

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

    @Test
    @WithMockUser(username = "attacker@example.com")
    void authenticatedUserCannotDeleteAnotherUsersResumeOverHttp() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"))
                .when(ownershipService)
                .requireOwnedResume(91L, "attacker@example.com");

        mockMvc.perform(delete("/api/resume/91"))
                .andExpect(status().isNotFound());

        verify(ownershipService).requireOwnedResume(91L, "attacker@example.com");
        verify(resumeService, never()).deleteResume(91L);
    }

    @Test
    @WithMockUser(username = "attacker@example.com")
    void authenticatedUserCannotListAnotherUsersResumesOverHttp() throws Exception {
        when(ownershipService.requireCurrentUserId("attacker@example.com")).thenReturn(7L);

        mockMvc.perform(get("/api/resume/user/8"))
                .andExpect(status().isNotFound());

        verify(ownershipService).requireCurrentUserId("attacker@example.com");
        verify(resumeService, never()).getUserResumes(anyLong());
    }
}
