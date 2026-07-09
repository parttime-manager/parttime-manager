CREATE TABLE wage_history (
    id BIGINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    workplace_id BIGINT NOT NULL REFERENCES workplace(id),
    employee_id BIGINT NOT NULL REFERENCES app_user(id),
    effective_from DATE NOT NULL,
    hourly_wage INTEGER NOT NULL CHECK (hourly_wage >= 0),
    UNIQUE (workplace_id, employee_id, effective_from)
);

INSERT INTO wage_history (workplace_id, employee_id, effective_from, hourly_wage)
SELECT workplace_id, id, DATE '0001-01-01', hourly_wage
FROM app_user WHERE workplace_id IS NOT NULL AND role = 'EMPLOYEE';
