
CREATE SCHEMA IF NOT EXISTS core;

SET search_path TO core;

CREATE TABLE statement_templates (
    id                  BIGSERIAL PRIMARY KEY,
    code                VARCHAR(128) NOT NULL UNIQUE,
    title               VARCHAR(512) NOT NULL,
    description         TEXT,
    author_name         VARCHAR(256),
    status              VARCHAR(32)  NOT NULL,
    current_version_id  BIGINT,
    is_system           BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_statement_templates_status ON statement_templates (status);
CREATE INDEX idx_statement_templates_is_system
    ON statement_templates (is_system)
    WHERE is_system = TRUE;

CREATE TABLE statement_template_versions (
    id                        BIGSERIAL PRIMARY KEY,
    template_id               BIGINT       NOT NULL REFERENCES statement_templates (id) ON DELETE CASCADE,
    version_number            INTEGER      NOT NULL,
    status                    VARCHAR(32)  NOT NULL,
    change_comment            TEXT,
    parent_version_id         BIGINT       REFERENCES statement_template_versions (id) ON DELETE SET NULL,
    created_at                TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by                VARCHAR(256),
    metamodel_snapshot_json   TEXT,
    CONSTRAINT uq_template_version UNIQUE (template_id, version_number)
);

CREATE INDEX idx_template_version_template ON statement_template_versions (template_id);
CREATE INDEX idx_template_version_parent ON statement_template_versions (parent_version_id);

ALTER TABLE statement_templates
    ADD CONSTRAINT fk_templates_current_version
    FOREIGN KEY (current_version_id)
    REFERENCES statement_template_versions (id)
    ON DELETE SET NULL;

CREATE TABLE template_sheets (
    id                   BIGSERIAL PRIMARY KEY,
    template_version_id  BIGINT       NOT NULL REFERENCES statement_template_versions (id) ON DELETE CASCADE,
    title                VARCHAR(512) NOT NULL,
    order_num            INTEGER      NOT NULL DEFAULT 0,
    settings_json        TEXT
);

CREATE INDEX idx_template_sheets_version ON template_sheets (template_version_id);

CREATE TABLE template_columns (
    id                 BIGSERIAL PRIMARY KEY,
    template_sheet_id  BIGINT       NOT NULL REFERENCES template_sheets (id) ON DELETE CASCADE,
    column_key         VARCHAR(256) NOT NULL,
    column_kind        VARCHAR(32)  NOT NULL,
    title              VARCHAR(512) NOT NULL,
    order_num          INTEGER      NOT NULL DEFAULT 0,
    width              INTEGER,
    editable           BOOLEAN      NOT NULL DEFAULT FALSE,
    data_type          VARCHAR(32),
    grading_method     VARCHAR(32),
    source_ref         VARCHAR(512),
    config_json        TEXT,
    CONSTRAINT uq_template_columns_sheet_key UNIQUE (template_sheet_id, column_key)
);

CREATE INDEX idx_template_columns_sheet ON template_columns (template_sheet_id);
CREATE INDEX idx_template_columns_kind ON template_columns (column_kind);

CREATE TABLE template_column_groups (
    id                   BIGSERIAL PRIMARY KEY,
    template_sheet_id    BIGINT       NOT NULL REFERENCES template_sheets (id) ON DELETE CASCADE,
    parent_group_id      BIGINT REFERENCES template_column_groups (id) ON DELETE CASCADE,
    title                VARCHAR(512) NOT NULL,
    order_num            INTEGER      NOT NULL DEFAULT 0,
    collapsed_by_default BOOLEAN      NOT NULL DEFAULT FALSE,
    primary_column_id    BIGINT REFERENCES template_columns (id) ON DELETE SET NULL
);

CREATE INDEX idx_template_column_groups_sheet ON template_column_groups (template_sheet_id);
CREATE INDEX idx_template_column_groups_parent ON template_column_groups (parent_group_id);

CREATE TABLE template_group_columns (
    group_id   BIGINT NOT NULL REFERENCES template_column_groups (id) ON DELETE CASCADE,
    column_id  BIGINT NOT NULL REFERENCES template_columns (id) ON DELETE CASCADE,
    order_num  INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (group_id, column_id)
);

CREATE TABLE template_formulas (
    id                   BIGSERIAL PRIMARY KEY,
    template_version_id  BIGINT       NOT NULL REFERENCES statement_template_versions (id) ON DELETE CASCADE,
    target_column_id     BIGINT       NOT NULL REFERENCES template_columns (id) ON DELETE CASCADE,
    title                VARCHAR(512),
    expression           TEXT         NOT NULL,
    formula_scope        VARCHAR(32)  NOT NULL DEFAULT 'COLUMN'
);

CREATE INDEX idx_template_formulas_version ON template_formulas (template_version_id);

CREATE TABLE template_formula_dependencies (
    formula_id             BIGINT NOT NULL REFERENCES template_formulas (id) ON DELETE CASCADE,
    depends_on_column_id   BIGINT NOT NULL REFERENCES template_columns (id) ON DELETE CASCADE,
    PRIMARY KEY (formula_id, depends_on_column_id)
);

CREATE TABLE template_validation_rules (
    id                  BIGSERIAL PRIMARY KEY,
    template_column_id  BIGINT       NOT NULL REFERENCES template_columns (id) ON DELETE CASCADE,
    input_type          VARCHAR(32)  NOT NULL,
    editable            BOOLEAN      NOT NULL DEFAULT TRUE,
    required            BOOLEAN      NOT NULL DEFAULT FALSE,
    min_value           DOUBLE PRECISION,
    max_value           DOUBLE PRECISION,
    default_value       VARCHAR(512),
    error_message       VARCHAR(1024),
    options_json        TEXT
);

CREATE INDEX idx_template_validation_rules_column ON template_validation_rules (template_column_id);

CREATE TABLE template_formatting_rules (
    id                  BIGSERIAL PRIMARY KEY,
    template_column_id  BIGINT       NOT NULL REFERENCES template_columns (id) ON DELETE CASCADE,
    scope               VARCHAR(32)  NOT NULL DEFAULT 'ALL',
    date_format         VARCHAR(64),
    font_family         VARCHAR(128),
    font_size           INTEGER,
    text_color          VARCHAR(16),
    background_color    VARCHAR(16),
    bold                BOOLEAN,
    italic              BOOLEAN,
    horizontal_align    VARCHAR(16),
    vertical_align      VARCHAR(16),
    wrap_text           BOOLEAN
);

CREATE INDEX idx_template_formatting_column ON template_formatting_rules (template_column_id);

CREATE TABLE template_conditional_formatting_rules (
    id                  BIGSERIAL PRIMARY KEY,
    template_column_id  BIGINT       NOT NULL REFERENCES template_columns (id) ON DELETE CASCADE,
    apply_to            VARCHAR(16)  NOT NULL DEFAULT 'CELL',
    condition_type      VARCHAR(32)  NOT NULL,
    condition_value     VARCHAR(512),
    text_color          VARCHAR(16),
    background_color    VARCHAR(16),
    bold                BOOLEAN,
    italic              BOOLEAN,
    strikethrough       BOOLEAN,
    priority            INTEGER      NOT NULL DEFAULT 0
);

CREATE INDEX idx_template_cond_formatting_column ON template_conditional_formatting_rules (template_column_id);

CREATE TABLE teachers (
    id         BIGSERIAL PRIMARY KEY,
    full_name  VARCHAR(256) NOT NULL,
    email      VARCHAR(256),
    department VARCHAR(256),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_teachers_email ON teachers (LOWER(email)) WHERE email IS NOT NULL;

CREATE TABLE academic_groups (
    id         BIGSERIAL PRIMARY KEY,
    code       VARCHAR(64)  NOT NULL UNIQUE,
    title      VARCHAR(256) NOT NULL,
    faculty    VARCHAR(256),
    status     VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE students (
    id                    BIGSERIAL PRIMARY KEY,
    full_name             VARCHAR(256) NOT NULL,
    email                 VARCHAR(256),
    is_active             BOOLEAN      NOT NULL DEFAULT TRUE,
    subgroup              VARCHAR(64),
    student_book_number   VARCHAR(64),
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_students_email ON students (LOWER(email)) WHERE email IS NOT NULL;
CREATE UNIQUE INDEX uq_students_book_number ON students (student_book_number) WHERE student_book_number IS NOT NULL;

CREATE TABLE group_students (
    id         BIGSERIAL PRIMARY KEY,
    group_id   BIGINT NOT NULL REFERENCES academic_groups (id) ON DELETE CASCADE,
    student_id BIGINT NOT NULL REFERENCES students (id) ON DELETE CASCADE,
    joined_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    left_at    TIMESTAMP WITH TIME ZONE,
    is_active  BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_group_students_group ON group_students (group_id);
CREATE INDEX idx_group_students_student ON group_students (student_id);
CREATE UNIQUE INDEX uq_group_students_active ON group_students (group_id, student_id) WHERE is_active;

CREATE TABLE discipline_offerings (
    id             BIGSERIAL PRIMARY KEY,
    title          VARCHAR(512) NOT NULL,
    faculty        VARCHAR(256),
    semester       VARCHAR(32)  NOT NULL,
    academic_year  VARCHAR(16)  NOT NULL,
    teacher_id     BIGINT REFERENCES teachers (id) ON DELETE SET NULL,
    exam_type      VARCHAR(32),
    description    TEXT,
    status         VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_offerings_teacher ON discipline_offerings (teacher_id);
CREATE INDEX idx_offerings_year_semester ON discipline_offerings (academic_year, semester);

CREATE TABLE offering_groups (
    id           BIGSERIAL PRIMARY KEY,
    offering_id  BIGINT NOT NULL REFERENCES discipline_offerings (id) ON DELETE CASCADE,
    group_id     BIGINT NOT NULL REFERENCES academic_groups (id) ON DELETE CASCADE,
    CONSTRAINT uq_offering_group UNIQUE (offering_id, group_id)
);

CREATE TABLE statement_instances (
    id                      BIGSERIAL PRIMARY KEY,
    template_version_id     BIGINT       NOT NULL REFERENCES statement_template_versions (id),
    discipline_offering_id  BIGINT       NOT NULL REFERENCES discipline_offerings (id),
    status                  VARCHAR(32)  NOT NULL,
    generation_mode         VARCHAR(32)  NOT NULL DEFAULT 'EXPORT',
    title                   VARCHAR(512),
    created_by              VARCHAR(256),
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_statement_instances_status ON statement_instances (status);
CREATE INDEX idx_statement_instances_offering ON statement_instances (discipline_offering_id);

CREATE TABLE statement_sheet_instances (
    id                     BIGSERIAL PRIMARY KEY,
    statement_instance_id  BIGINT       NOT NULL REFERENCES statement_instances (id) ON DELETE CASCADE,
    template_sheet_id      BIGINT       NOT NULL REFERENCES template_sheets (id),
    title                  VARCHAR(512) NOT NULL,
    order_num              INTEGER      NOT NULL DEFAULT 0,
    external_sheet_key     VARCHAR(128)
);

CREATE INDEX idx_sheet_instances_statement ON statement_sheet_instances (statement_instance_id);

CREATE TABLE statement_rows (
    id                         BIGSERIAL PRIMARY KEY,
    statement_sheet_instance_id BIGINT       NOT NULL REFERENCES statement_sheet_instances (id) ON DELETE CASCADE,
    row_kind                   VARCHAR(32)  NOT NULL,
    student_id                 BIGINT REFERENCES students (id) ON DELETE SET NULL,
    group_id                   BIGINT REFERENCES academic_groups (id) ON DELETE SET NULL,
    row_order                  INTEGER      NOT NULL DEFAULT 0,
    display_label              VARCHAR(512) NOT NULL
);

CREATE INDEX idx_statement_rows_sheet ON statement_rows (statement_sheet_instance_id);
CREATE INDEX idx_statement_rows_student ON statement_rows (student_id);

CREATE TABLE statement_column_bindings (
    id                          BIGSERIAL PRIMARY KEY,
    statement_sheet_instance_id BIGINT       NOT NULL REFERENCES statement_sheet_instances (id) ON DELETE CASCADE,
    template_column_id          BIGINT       NOT NULL REFERENCES template_columns (id),
    binding_key                 VARCHAR(128) NOT NULL,
    column_order                INTEGER      NOT NULL DEFAULT 0,
    column_kind                 VARCHAR(32)  NOT NULL,
    title_snapshot              VARCHAR(512) NOT NULL,
    editable                    BOOLEAN      NOT NULL DEFAULT FALSE,
    provider_metadata_json      TEXT,
    CONSTRAINT uq_statement_column_bindings_key UNIQUE (statement_sheet_instance_id, binding_key)
);

CREATE INDEX idx_statement_column_bindings_sheet ON statement_column_bindings (statement_sheet_instance_id);

CREATE TABLE statement_cells (
    id                    BIGSERIAL PRIMARY KEY,
    statement_row_id      BIGINT NOT NULL REFERENCES statement_rows (id) ON DELETE CASCADE,
    column_binding_id     BIGINT NOT NULL REFERENCES statement_column_bindings (id) ON DELETE CASCADE,
    value_text            TEXT,
    value_number          DOUBLE PRECISION,
    value_boolean         BOOLEAN,
    value_date            DATE,
    value_datetime        TIMESTAMP WITH TIME ZONE,
    value_json            JSONB,
    value_source          VARCHAR(32) NOT NULL DEFAULT 'EMPTY',
    computed_display      VARCHAR(1024),
    last_updated_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    aggregated_at         TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_statement_cells_row_binding UNIQUE (statement_row_id, column_binding_id)
);

CREATE INDEX idx_statement_cells_row ON statement_cells (statement_row_id);
CREATE INDEX idx_statement_cells_binding ON statement_cells (column_binding_id);

CREATE TABLE statement_cell_attempt (
    id                BIGSERIAL PRIMARY KEY,
    statement_cell_id BIGINT NOT NULL REFERENCES statement_cells (id) ON DELETE CASCADE,
    attempt_index     INT    NOT NULL,
    value_text        TEXT,
    value_number      DOUBLE PRECISION,
    value_boolean     BOOLEAN,
    value_date        DATE,
    value_datetime    TIMESTAMP WITH TIME ZONE,
    value_json        JSONB,
    noted_at          DATE,
    note              TEXT,
    value_source      TEXT NOT NULL DEFAULT 'EMPTY',
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_attempt_cell_index UNIQUE (statement_cell_id, attempt_index)
);

CREATE INDEX idx_attempt_cell ON statement_cell_attempt (statement_cell_id);

CREATE TABLE export_jobs (
    id                    BIGSERIAL PRIMARY KEY,
    statement_instance_id BIGINT       NOT NULL REFERENCES statement_instances (id) ON DELETE CASCADE,
    provider_type         VARCHAR(32)  NOT NULL,
    status                VARCHAR(32)  NOT NULL,
    attempt_count         INTEGER      NOT NULL DEFAULT 0,
    error_message         TEXT,
    requested_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    started_at            TIMESTAMP WITH TIME ZONE,
    finished_at           TIMESTAMP WITH TIME ZONE,
    requested_by          VARCHAR(256)
);

CREATE INDEX idx_export_jobs_statement ON export_jobs (statement_instance_id);
CREATE INDEX idx_export_jobs_status ON export_jobs (status);

CREATE TABLE statement_exports (
    id                     BIGSERIAL PRIMARY KEY,
    statement_instance_id  BIGINT       NOT NULL REFERENCES statement_instances (id) ON DELETE CASCADE,
    provider_type          VARCHAR(32)  NOT NULL,
    external_document_id   VARCHAR(512),
    external_url           VARCHAR(1024),
    provider_status        VARCHAR(64),
    provider_metadata_json TEXT,
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_statement_exports_instance_provider UNIQUE (statement_instance_id, provider_type)
);
