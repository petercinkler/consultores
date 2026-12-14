-- Clients (who is billed), contractor profiles (who bills) and projects (what hours are logged on).

CREATE TABLE client (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    rut          varchar(12)  NOT NULL UNIQUE,      -- normalized, e.g. 76543210-3
    razon_social varchar(200) NOT NULL,
    giro         varchar(200),
    direccion    varchar(200),
    comuna       varchar(100),
    active       boolean      NOT NULL DEFAULT true,
    version      bigint       NOT NULL DEFAULT 0,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE contractor (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id       bigint        NOT NULL UNIQUE REFERENCES app_user (id),
    rut           varchar(12)   NOT NULL UNIQUE,
    document_type varchar(20)   NOT NULL CHECK (document_type IN ('FACTURA', 'BOLETA_HONORARIOS')),
    rate_currency varchar(3)    NOT NULL CHECK (rate_currency IN ('CLP', 'UF')),
    hourly_rate   numeric(12, 4) NOT NULL CHECK (hourly_rate >= 0),
    version       bigint        NOT NULL DEFAULT 0,
    created_at    timestamptz   NOT NULL DEFAULT now(),
    updated_at    timestamptz   NOT NULL DEFAULT now()
);

CREATE TABLE project (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    client_id  bigint       NOT NULL REFERENCES client (id),
    name       varchar(150) NOT NULL,
    manager_id bigint       NOT NULL REFERENCES app_user (id),
    active     boolean      NOT NULL DEFAULT true,
    version    bigint       NOT NULL DEFAULT 0,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now(),
    UNIQUE (client_id, name)
);

CREATE INDEX project_manager_idx ON project (manager_id);

-- Which contractors may log hours on which project.
CREATE TABLE project_contractor (
    project_id    bigint NOT NULL REFERENCES project (id) ON DELETE CASCADE,
    contractor_id bigint NOT NULL REFERENCES contractor (id) ON DELETE CASCADE,
    PRIMARY KEY (project_id, contractor_id)
);
