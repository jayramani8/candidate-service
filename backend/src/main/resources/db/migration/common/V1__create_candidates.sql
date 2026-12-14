-- Core schema. Kept to portable SQL so it runs unchanged on PostgreSQL and on H2 (PostgreSQL mode).

CREATE TABLE candidates (
    id                  UUID                     NOT NULL,
    version             BIGINT                   NOT NULL,
    first_name          VARCHAR(100)             NOT NULL,
    last_name           VARCHAR(100)             NOT NULL,
    email               VARCHAR(254)             NOT NULL,
    phone               VARCHAR(20),
    current_title       VARCHAR(150),
    current_company     VARCHAR(150),
    location            VARCHAR(100),
    years_of_experience INTEGER                  NOT NULL,
    status              VARCHAR(20)              NOT NULL,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_candidates PRIMARY KEY (id),
    -- Emails are lower-cased by the application, so a plain unique constraint is case-insensitive.
    CONSTRAINT uk_candidates_email UNIQUE (email),
    CONSTRAINT ck_candidates_experience CHECK (years_of_experience BETWEEN 0 AND 60)
);

-- Equality / range filters and the default sort order.
CREATE INDEX idx_candidates_status ON candidates (status);
CREATE INDEX idx_candidates_experience ON candidates (years_of_experience);
CREATE INDEX idx_candidates_created_at ON candidates (created_at);

CREATE TABLE candidate_skills (
    candidate_id UUID        NOT NULL,
    skill        VARCHAR(50) NOT NULL,
    CONSTRAINT pk_candidate_skills PRIMARY KEY (candidate_id, skill),
    -- Deleting a candidate removes their skills in the same statement.
    CONSTRAINT fk_candidate_skills_candidate
        FOREIGN KEY (candidate_id) REFERENCES candidates (id) ON DELETE CASCADE
);

-- "Which candidates have skill X?" is answered from this index alone.
CREATE INDEX idx_candidate_skills_skill ON candidate_skills (skill, candidate_id);
