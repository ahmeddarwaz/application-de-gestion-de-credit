-- =============================================================================
-- V2__seed_loan_types.sql
-- Seed reference data for loan_type (DEMANDE-01)
-- Three v1 loan products: Pret Personnel, Pret Immobilier, Pret Auto
-- Column names must match loan_type table created in V1
-- =============================================================================

INSERT INTO loan_type (id, code, label, default_rate, min_amount, max_amount, max_duration_months, created_at, updated_at)
VALUES
    (nextval('bcms_seq'), 'PRET_PERSONNEL',   'Pret Personnel',   8.00,   5000.00,   500000.00,   84,  now(), now()),
    (nextval('bcms_seq'), 'PRET_IMMOBILIER',  'Pret Immobilier',  4.00, 100000.00, 5000000.00,  300,  now(), now()),
    (nextval('bcms_seq'), 'PRET_AUTO',        'Pret Auto',        6.00,  20000.00, 1000000.00,   84,  now(), now());
