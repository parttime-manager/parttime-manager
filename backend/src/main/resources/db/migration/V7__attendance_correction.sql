CREATE TABLE attendance_correction (
    id BIGINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    shift_id BIGINT NOT NULL REFERENCES shift(id),
    employee_id BIGINT NOT NULL REFERENCES app_user(id),
    previous_in TIMESTAMPTZ,
    previous_out TIMESTAMPTZ,
    requested_in TIMESTAMPTZ NOT NULL,
    requested_out TIMESTAMPTZ NOT NULL,
    reason VARCHAR(300) NOT NULL,
    requested_at TIMESTAMPTZ NOT NULL,
    approved BOOLEAN,
    decided_by BIGINT REFERENCES app_user(id),
    decided_at TIMESTAMPTZ,
    CHECK (requested_in < requested_out)
);
CREATE UNIQUE INDEX one_pending_correction ON attendance_correction(shift_id) WHERE approved IS NULL;
