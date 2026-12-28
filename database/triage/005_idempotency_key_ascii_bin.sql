-- BUG-04: idempotency keys are opaque, case-sensitive ASCII strings.
-- 004_registration.sql is an already-merged migration and must not be edited.
-- Application validation uses: ^[A-Za-z0-9_-]{1,128}$ and never trims or normalizes keys.
--
-- Before applying this migration to a database that already contains keys outside that
-- format, inspect them with the following query. This migration does not rewrite or delete
-- those rows; ALTER TABLE will fail if existing values cannot be stored as ASCII.
--
-- SELECT id, patient_id, request_key FROM triage_registration_request
-- WHERE request_key NOT REGEXP '^[A-Za-z0-9_-]{1,128}$';
-- SELECT id, encounter_id, operation_id, request_key FROM triage_encounter_request
-- WHERE request_key NOT REGEXP '^[A-Za-z0-9_-]{1,128}$';

ALTER TABLE triage_registration_request
    MODIFY request_key VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL;

ALTER TABLE triage_encounter_request
    MODIFY request_key VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL;
