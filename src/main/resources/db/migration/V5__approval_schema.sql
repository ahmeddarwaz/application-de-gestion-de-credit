-- =============================================================================
-- V5__approval_schema.sql
-- Phase 5: Credit Approval & Repayment Schedule schema changes
--
-- Change 1 (D-03): Add nullable rejection_reason to demande_credit.
--   Only populated when status = 'REFUSEE'; all other statuses leave it NULL.
--
-- Change 2 (D-06): Tighten credit.start_date to NOT NULL.
--   Safe: no Credit rows exist before Phase 5 (no approval workflow yet).
--   If seeded data exists with NULL start_date, run:
--     UPDATE credit SET start_date = NOW() WHERE start_date IS NULL;
--   before applying this migration.
-- =============================================================================

ALTER TABLE demande_credit
    ADD COLUMN rejection_reason VARCHAR(2000);

ALTER TABLE credit
    ALTER COLUMN start_date SET NOT NULL;
