-- Align catalogue letter with Hibernate String (VARCHAR) — CHAR(1) was bpchar and failed validate.
ALTER TABLE practice_service_category
    ALTER COLUMN letter TYPE VARCHAR(1);
