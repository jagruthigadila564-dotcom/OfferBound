-- Initial schema for fresh OfferBound installations.
-- Existing non-empty databases are baselined at version 1; compare their schema
-- with this definition and Hibernate validation before enabling Flyway in production.

CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE resumes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    file_name VARCHAR(255) NOT NULL,
    file_type VARCHAR(255) NULL,
    file_path VARCHAR(255) NULL,
    uploaded_at DATETIME(6) NULL,
    resume_text LONGTEXT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_resumes_user_id (user_id),
    CONSTRAINT fk_resumes_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE analysis (
    id BIGINT NOT NULL AUTO_INCREMENT,
    resume_id BIGINT NULL,
    job_description TEXT NULL,
    ats_score INT NOT NULL,
    matched_skills TEXT NULL,
    missing_skills TEXT NULL,
    strengths TEXT NULL,
    weaknesses TEXT NULL,
    suggestions TEXT NULL,
    created_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_analysis_resume_id (resume_id),
    CONSTRAINT fk_analysis_resume FOREIGN KEY (resume_id) REFERENCES resumes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
