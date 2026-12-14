-- One timesheet per contractor and ISO week. Each project in a submitted week is reviewed by
-- that project's manager; the week is APPROVED when every review is, REJECTED when any is.

CREATE TABLE timesheet (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    contractor_id bigint      NOT NULL REFERENCES contractor (id),
    week_start    date        NOT NULL CHECK (extract(isodow FROM week_start) = 1),  -- a Monday
    status        varchar(20) NOT NULL CHECK (status IN ('DRAFT', 'SUBMITTED', 'APPROVED', 'REJECTED')),
    submitted_at  timestamptz,
    version       bigint      NOT NULL DEFAULT 0,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    UNIQUE (contractor_id, week_start)
);

CREATE TABLE time_entry (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    timesheet_id bigint       NOT NULL REFERENCES timesheet (id) ON DELETE CASCADE,
    project_id   bigint       NOT NULL REFERENCES project (id),
    work_date    date         NOT NULL,
    -- Quarter-hour steps, at most a full day.
    hours        numeric(4, 2) NOT NULL CHECK (hours > 0 AND hours <= 24 AND hours * 4 = trunc(hours * 4)),
    UNIQUE (timesheet_id, project_id, work_date)
);

CREATE INDEX time_entry_project_idx ON time_entry (project_id);

CREATE TABLE timesheet_review (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    timesheet_id bigint      NOT NULL REFERENCES timesheet (id) ON DELETE CASCADE,
    project_id   bigint      NOT NULL REFERENCES project (id),
    status       varchar(20) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    decided_by   bigint      REFERENCES app_user (id),
    decided_at   timestamptz,
    comment      varchar(500),
    UNIQUE (timesheet_id, project_id),
    CHECK (status <> 'REJECTED' OR comment IS NOT NULL)
);

CREATE INDEX timesheet_review_pending_idx ON timesheet_review (project_id) WHERE status = 'PENDING';
