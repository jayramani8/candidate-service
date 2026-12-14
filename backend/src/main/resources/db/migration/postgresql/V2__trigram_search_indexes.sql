-- PostgreSQL only: trigram indexes so the free-text search ("contains", case-insensitive)
-- can use an index instead of scanning every row. Each expression matches the one the
-- application generates in CandidateSpecifications, which is what lets the planner use it.

CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_candidates_full_name_trgm
    ON candidates USING gin (lower(first_name || ' ' || last_name) gin_trgm_ops);
CREATE INDEX idx_candidates_email_trgm
    ON candidates USING gin (lower(email) gin_trgm_ops);
CREATE INDEX idx_candidates_title_trgm
    ON candidates USING gin (lower(current_title) gin_trgm_ops);
CREATE INDEX idx_candidates_company_trgm
    ON candidates USING gin (lower(current_company) gin_trgm_ops);
CREATE INDEX idx_candidates_location_trgm
    ON candidates USING gin (lower(location) gin_trgm_ops);
