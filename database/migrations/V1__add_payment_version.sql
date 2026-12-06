-- Safe, additive migration for optimistic locking of payment status transitions.
-- PostgreSQL 9.6+; existing rows receive version 0 through the DEFAULT.
-- Run in a maintenance window and take a backup before applying to production.

BEGIN;

ALTER TABLE payment
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

COMMIT;
