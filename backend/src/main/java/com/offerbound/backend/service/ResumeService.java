package com.offerbound.backend.service;

import com.offerbound.backend.dto.ResumeResponse;
import com.offerbound.backend.entity.Resume;
import com.offerbound.backend.entity.User;
import com.offerbound.backend.repository.ResumeRepository;
import com.offerbound.backend.repository.UserRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ResumeService {
    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final int MAX_PDF_PAGES = 100;

    private final ResumeRepository resumeRepository;
    private final UserRepository userRepository;
    private final Path uploadRoot;

    public ResumeService(
            ResumeRepository resumeRepository,
            UserRepository userRepository,
            @Value("${app.upload.dir:./var/private-uploads}") String uploadDirectory
    ) {
        this.resumeRepository = resumeRepository;
        this.userRepository = userRepository;
        this.uploadRoot = Paths.get(uploadDirectory).toAbsolutePath().normalize();
    }

    public ResumeResponse uploadResume(Long userId, MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A PDF resume is required");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Resume exceeds the 5 MB limit");
        }

        byte[] bytes = file.getBytes();
        validatePdf(bytes);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Files.createDirectories(uploadRoot);
        String storageName = UUID.randomUUID() + ".pdf";
        Path destination = uploadRoot.resolve(storageName).normalize();
        if (!destination.getParent().equals(uploadRoot)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid upload destination");
        }

        String displayName = safeDisplayName(file.getOriginalFilename());
        boolean stored = false;
        try {
            Files.copy(new java.io.ByteArrayInputStream(bytes), destination, StandardCopyOption.REPLACE_EXISTING);
            stored = true;

            Resume resume = new Resume();
            resume.setFileName(displayName);
            // Never trust the browser-provided content type.
            resume.setFileType("application/pdf");
            resume.setFilePath(destination.toString());
            resume.setUser(user);
            resume.setUploadedAt(LocalDateTime.now());

            Resume saved = resumeRepository.save(resume);
            return new ResumeResponse(saved.getId(), saved.getFileName(), saved.getFileType(), saved.getUploadedAt());
        } catch (RuntimeException | IOException exception) {
            if (stored) {
                Files.deleteIfExists(destination);
            }
            throw exception;
        }
    }

    private void validatePdf(byte[] bytes) {
        if (bytes.length < 8 || !new String(bytes, 0, Math.min(bytes.length, 8),
                java.nio.charset.StandardCharsets.US_ASCII).startsWith("%PDF-")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file is not a valid PDF");
        }
        try (PDDocument document = PDDocument.load(bytes)) {
            if (document.isEncrypted() || document.getNumberOfPages() < 1
                    || document.getNumberOfPages() > MAX_PDF_PAGES) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PDF is encrypted or has an unsupported page count");
            }
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded PDF could not be validated");
        }
    }

    private String safeDisplayName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return "resume.pdf";
        }
        String normalized = originalName.replace('\\', '/');
        String basename = normalized.substring(normalized.lastIndexOf('/') + 1);
        StringBuilder safeName = new StringBuilder();
        for (int i = 0; i < basename.length(); i++) {
            char ch = basename.charAt(i);
            if (!Character.isISOControl(ch)) {
                safeName.append(ch);
            }
        }
        String cleaned = safeName.toString().trim();
        if (cleaned.isBlank()) {
            return "resume.pdf";
        }
        return cleaned.length() > 120 ? cleaned.substring(cleaned.length() - 120) : cleaned;
    }

    public List<ResumeResponse> getUserResumes(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        List<ResumeResponse> response = new ArrayList<>();
        for (Resume resume : resumeRepository.findByUser(user)) {
            response.add(new ResumeResponse(resume.getId(), resume.getFileName(),
                    resume.getFileType(), resume.getUploadedAt()));
        }
        return response;
    }

    public String deleteResume(Long resumeId) throws IOException {
        Resume resume = resumeRepository.findById(resumeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));
        Path storedPath = Paths.get(resume.getFilePath()).toAbsolutePath().normalize();
        if (!storedPath.startsWith(uploadRoot)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Stored resume path is invalid");
        }
        Files.deleteIfExists(storedPath);
        resumeRepository.delete(resume);
        return "Resume Deleted Successfully";
    }
}