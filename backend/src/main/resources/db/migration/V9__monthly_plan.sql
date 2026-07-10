CREATE TABLE monthly_plan (
    id BIGINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    workplace_id BIGINT NOT NULL REFERENCES workplace(id),
    user_id BIGINT NOT NULL REFERENCES app_user(id),
    period_key VARCHAR(7) NOT NULL,
    revision BIGINT NOT NULL,
    UNIQUE (workplace_id, period_key, user_id)
);
CREATE TABLE plan_entry (
    plan_id BIGINT NOT NULL REFERENCES monthly_plan(id) ON DELETE CASCADE,
    entry_key VARCHAR(40) NOT NULL,
    entry_value VARCHAR(19) NOT NULL,
    PRIMARY KEY (plan_id, entry_key)
);
