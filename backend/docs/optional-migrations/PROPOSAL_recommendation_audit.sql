-- =====================================================================================
-- OPTIONAL MIGRATION PROPOSAL - NOT APPLIED AUTOMATICALLY
--
-- This file is deliberately OUTSIDE src/main/resources/db/migration, so Flyway never runs it,
-- and the application does NOT depend on these columns. Production uses ddl-auto=validate and
-- Flyway is disabled there, so nothing changes in the shared database unless a DBA applies it.
--
-- Why: the existing policy_recommendations table cannot store every audit field.
-- What the application does TODAY without these columns:
--   customer_goal   <- goals + preferred term + preferred type (one text, max 500 characters)
--   customer_age    <- calculated age
--   ai_model        <- configured Bedrock model id (BEDROCK_CONVERSE_MODEL)
--   created_at      <- recommendation timestamp (database default)
--   request id, rank, prompt version, model version -> returned by the API and written to the
--                      application log as "AUDIT recommendation: ..." lines
--   selected for registration -> written to the log as "AUDIT recommendation selected: ..."
--                      (also derivable: a policy exists for the same customer + product created later)
--
-- If approved, apply this ONCE (as V3 locally / by a DBA in production), then map the new
-- columns in PolicyRecommendation.java and set them in RecommendationService / PolicyService.
-- =====================================================================================

ALTER TABLE policy_recommendations
    ADD COLUMN request_id            UUID,          -- groups the rows of one AI run
    ADD COLUMN recommendation_rank   INTEGER,       -- 1 = best match
    ADD COLUMN preferred_term_years  INTEGER,
    ADD COLUMN preferred_policy_type VARCHAR(50),
    ADD COLUMN model_version         VARCHAR(100),  -- only when Bedrock reports it
    ADD COLUMN prompt_version        VARCHAR(20),
    ADD COLUMN selected_for_registration BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN selected_policy_id    BIGINT REFERENCES customer_policies (policy_id);

ALTER TABLE policy_recommendations
    ADD CONSTRAINT chk_recommendation_rank CHECK (recommendation_rank IS NULL OR recommendation_rank > 0);

CREATE INDEX idx_recommendations_request ON policy_recommendations (request_id);
