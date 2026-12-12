package com.offerbound.backend.service;

import com.offerbound.backend.entity.Resume;
import com.offerbound.backend.entity.User;
import com.offerbound.backend.repository.ResumeRepository;
import com.offerbound.backend.repository.UserRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ResumeServiceUploadTest {
    @TempDir
    Path tempDir;

    private ResumeRepository resumeRepository;
    private UserRepository userRepository;
    private ResumeService resumeService;
    private User user;

    @BeforeEach
    void setUp() {
        resumeRepository = mock(ResumeRepository.class);
        userRepository = mock(UserRepository.class);
        user = mock(User.class);
        resumeService = new ResumeService(resumeRepository, userRepository, tempDir.toString());
        when(userRepository.findById(9L)).thenReturn(Optional.of(user));
        when(resumeRepository.save(any(Resume.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void rejectsNonPdfEvenWhenBrowserClaimsPdfContentType() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "not a pdf".getBytes()
        );

        assertThrows(ResponseStatusException.class, () -> resumeService.uploadResume(9L, file));
        verifyNoInteractions(userRepository);
        verifyNoInteractions(resumeRepository);
    }

    @Test
    void storesValidPdfUnderOpaqueNameAndIgnoresClientPath() throws Exception {
        byte[] pdf = createPdf();
        MockMultipartFile file = new MockMultipartFile(
                "file", "../../private/identity.pdf", "text/plain", pdf
        );

        resumeService.uploadResume(9L, file);

        var captor = org.mockito.ArgumentCaptor.forClass(Resume.class);
        verify(resumeRepository).save(captor.capture());
        Resume saved = captor.getValue();
        Path stored = Path.of(saved.getFilePath()).toAbsolutePath().normalize();

        assertEquals(tempDir.toAbsolutePath().normalize(), stored.getParent());
        assertTrue(stored.getFileName().toString().matches("[0-9a-fA-F-]{36}\\.pdf"));
        assertEquals("identity.pdf", saved.getFileName());
        assertEquals("application/pdf", saved.getFileType());
        assertTrue(Files.isRegularFile(stored));
    }

    @Test
    void removesStoredFileWhenDatabaseSaveFails() throws Exception {
        when(resumeRepository.save(any(Resume.class))).thenThrow(new IllegalStateException("database unavailable"));
        MockMultipartFile file = new MockMultipartFile("file", "resume.pdf", "application/pdf", createPdf());

        assertThrows(IllegalStateException.class, () -> resumeService.uploadResume(9L, file));

        try (var files = Files.list(tempDir)) {
            assertEquals(0, files.count());
        }
    }

    private byte[] createPdf() throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.addPage(new PDPage());
            document.save(output);
            return output.toByteArray();
        }
    }
}
