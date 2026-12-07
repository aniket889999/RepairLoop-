-- RepairLoop schema (MySQL 8.x; also runs on H2 in MySQL mode for local/test profiles)

CREATE TABLE users (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name      VARCHAR(100) NOT NULL,
    email          VARCHAR(150) NOT NULL,
    password_hash  VARCHAR(255) NOT NULL,
    phone          VARCHAR(20),
    role           VARCHAR(20)  NOT NULL,
    enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE device_models (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    category          VARCHAR(30)   NOT NULL,
    brand             VARCHAR(60)   NOT NULL,
    model_name        VARCHAR(120)  NOT NULL,
    release_year      INT,
    replacement_cost  DECIMAL(12,2) NOT NULL,
    created_at        DATETIME(6)   NOT NULL,
    updated_at        DATETIME(6)   NOT NULL,
    CONSTRAINT uk_device_models UNIQUE (brand, model_name)
);
CREATE INDEX idx_device_models_cat_brand ON device_models (category, brand);

CREATE TABLE device_model_specs (
    device_model_id BIGINT       NOT NULL,
    spec_key        VARCHAR(60)  NOT NULL,
    spec_value      VARCHAR(120),
    PRIMARY KEY (device_model_id, spec_key),
    CONSTRAINT fk_dms_model FOREIGN KEY (device_model_id) REFERENCES device_models (id) ON DELETE CASCADE
);

CREATE TABLE devices (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id         BIGINT      NOT NULL,
    device_model_id  BIGINT      NOT NULL,
    nickname         VARCHAR(80),
    serial_number    VARCHAR(80),
    purchase_year    INT,
    created_at       DATETIME(6) NOT NULL,
    updated_at       DATETIME(6) NOT NULL,
    CONSTRAINT fk_devices_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT fk_devices_model FOREIGN KEY (device_model_id) REFERENCES device_models (id)
);

CREATE TABLE parts (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    name             VARCHAR(150)  NOT NULL,
    part_number      VARCHAR(60)   NOT NULL,
    category         VARCHAR(30)   NOT NULL,
    device_category  VARCHAR(30)   NOT NULL,
    brand            VARCHAR(60),
    quality          VARCHAR(20)   NOT NULL,
    price            DECIMAL(12,2) NOT NULL,
    stock            INT           NOT NULL DEFAULT 0,
    supplier_name    VARCHAR(100),
    warranty_months  INT           NOT NULL DEFAULT 0,
    description      VARCHAR(1000),
    created_at       DATETIME(6)   NOT NULL,
    updated_at       DATETIME(6)   NOT NULL,
    CONSTRAINT uk_parts_number UNIQUE (part_number)
);
CREATE INDEX idx_parts_category ON parts (device_category, category);

CREATE TABLE part_specs (
    part_id     BIGINT       NOT NULL,
    spec_key    VARCHAR(60)  NOT NULL,
    spec_value  VARCHAR(120),
    PRIMARY KEY (part_id, spec_key),
    CONSTRAINT fk_part_specs_part FOREIGN KEY (part_id) REFERENCES parts (id) ON DELETE CASCADE
);

CREATE TABLE compatibility (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_model_id  BIGINT       NOT NULL,
    part_id          BIGINT       NOT NULL,
    verified         BOOLEAN      NOT NULL DEFAULT FALSE,
    notes            VARCHAR(300),
    created_at       DATETIME(6)  NOT NULL,
    updated_at       DATETIME(6)  NOT NULL,
    CONSTRAINT uk_compat_model_part UNIQUE (device_model_id, part_id),
    CONSTRAINT fk_compat_model FOREIGN KEY (device_model_id) REFERENCES device_models (id) ON DELETE CASCADE,
    CONSTRAINT fk_compat_part FOREIGN KEY (part_id) REFERENCES parts (id) ON DELETE CASCADE
);

CREATE TABLE technicians (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id           BIGINT        NOT NULL,
    business_name     VARCHAR(120)  NOT NULL,
    bio               VARCHAR(1000),
    city              VARCHAR(80),
    latitude          DOUBLE,
    longitude         DOUBLE,
    years_experience  INT           NOT NULL DEFAULT 0,
    labour_rate       DECIMAL(10,2) NOT NULL,
    available         BOOLEAN       NOT NULL DEFAULT TRUE,
    max_active_jobs   INT           NOT NULL DEFAULT 5,
    verified          BOOLEAN       NOT NULL DEFAULT FALSE,
    avg_rating        DOUBLE        NOT NULL DEFAULT 0,
    rating_count      INT           NOT NULL DEFAULT 0,
    completed_jobs    INT           NOT NULL DEFAULT 0,
    created_at        DATETIME(6)   NOT NULL,
    updated_at        DATETIME(6)   NOT NULL,
    CONSTRAINT uk_technicians_user UNIQUE (user_id),
    CONSTRAINT fk_technicians_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE technician_skills (
    technician_id BIGINT      NOT NULL,
    skill         VARCHAR(30) NOT NULL,
    PRIMARY KEY (technician_id, skill),
    CONSTRAINT fk_tech_skills FOREIGN KEY (technician_id) REFERENCES technicians (id) ON DELETE CASCADE
);

CREATE TABLE technician_device_categories (
    technician_id    BIGINT      NOT NULL,
    device_category  VARCHAR(30) NOT NULL,
    PRIMARY KEY (technician_id, device_category),
    CONSTRAINT fk_tech_devcat FOREIGN KEY (technician_id) REFERENCES technicians (id) ON DELETE CASCADE
);

CREATE TABLE repair_requests (
    id                      BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id             BIGINT        NOT NULL,
    device_id               BIGINT        NOT NULL,
    title                   VARCHAR(150)  NOT NULL,
    description             VARCHAR(2000) NOT NULL,
    status                  VARCHAR(30)   NOT NULL,
    primary_category        VARCHAR(30),
    diagnosis_confidence    INT,
    assigned_technician_id  BIGINT,
    accepted_estimate_id    BIGINT,
    latitude                DOUBLE,
    longitude               DOUBLE,
    completed_at            DATETIME(6),
    created_at              DATETIME(6)   NOT NULL,
    updated_at              DATETIME(6)   NOT NULL,
    CONSTRAINT fk_rr_customer FOREIGN KEY (customer_id) REFERENCES users (id),
    CONSTRAINT fk_rr_device FOREIGN KEY (device_id) REFERENCES devices (id),
    CONSTRAINT fk_rr_technician FOREIGN KEY (assigned_technician_id) REFERENCES technicians (id)
);
CREATE INDEX idx_rr_status ON repair_requests (status);

CREATE TABLE repair_request_symptoms (
    repair_request_id BIGINT      NOT NULL,
    symptom_code      VARCHAR(60) NOT NULL,
    PRIMARY KEY (repair_request_id, symptom_code),
    CONSTRAINT fk_rr_symptoms FOREIGN KEY (repair_request_id) REFERENCES repair_requests (id) ON DELETE CASCADE
);

CREATE TABLE repair_request_images (
    repair_request_id BIGINT       NOT NULL,
    position          INT          NOT NULL,
    file_name         VARCHAR(120) NOT NULL,
    PRIMARY KEY (repair_request_id, position),
    CONSTRAINT fk_rr_images FOREIGN KEY (repair_request_id) REFERENCES repair_requests (id) ON DELETE CASCADE
);

CREATE TABLE repair_estimates (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    repair_request_id  BIGINT        NOT NULL,
    technician_id      BIGINT        NOT NULL,
    part_id            BIGINT,
    labour_cost        DECIMAL(12,2) NOT NULL,
    parts_cost         DECIMAL(12,2) NOT NULL,
    total_cost         DECIMAL(12,2) NOT NULL,
    estimated_days     INT           NOT NULL,
    warranty_days      INT           NOT NULL DEFAULT 0,
    notes              VARCHAR(1000),
    status             VARCHAR(20)   NOT NULL,
    valid_until        DATETIME(6)   NOT NULL,
    created_at         DATETIME(6)   NOT NULL,
    updated_at         DATETIME(6)   NOT NULL,
    CONSTRAINT uk_estimate_request_tech UNIQUE (repair_request_id, technician_id),
    CONSTRAINT fk_est_request FOREIGN KEY (repair_request_id) REFERENCES repair_requests (id),
    CONSTRAINT fk_est_technician FOREIGN KEY (technician_id) REFERENCES technicians (id),
    CONSTRAINT fk_est_part FOREIGN KEY (part_id) REFERENCES parts (id)
);
CREATE INDEX idx_est_status ON repair_estimates (status, valid_until);

ALTER TABLE repair_requests
    ADD CONSTRAINT fk_rr_accepted_estimate FOREIGN KEY (accepted_estimate_id) REFERENCES repair_estimates (id);

CREATE TABLE repair_tracking (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    repair_request_id  BIGINT       NOT NULL,
    from_status        VARCHAR(30),
    to_status          VARCHAR(30)  NOT NULL,
    note               VARCHAR(500),
    changed_by_id      BIGINT,
    created_at         DATETIME(6)  NOT NULL,
    updated_at         DATETIME(6)  NOT NULL,
    CONSTRAINT fk_track_request FOREIGN KEY (repair_request_id) REFERENCES repair_requests (id),
    CONSTRAINT fk_track_user FOREIGN KEY (changed_by_id) REFERENCES users (id)
);

CREATE TABLE reviews (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    repair_request_id  BIGINT        NOT NULL,
    customer_id        BIGINT        NOT NULL,
    technician_id      BIGINT        NOT NULL,
    rating             INT           NOT NULL,
    comment            VARCHAR(1000),
    created_at         DATETIME(6)   NOT NULL,
    updated_at         DATETIME(6)   NOT NULL,
    CONSTRAINT uk_reviews_request UNIQUE (repair_request_id),
    CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT fk_rev_request FOREIGN KEY (repair_request_id) REFERENCES repair_requests (id),
    CONSTRAINT fk_rev_customer FOREIGN KEY (customer_id) REFERENCES users (id),
    CONSTRAINT fk_rev_technician FOREIGN KEY (technician_id) REFERENCES technicians (id)
);

CREATE TABLE diagnosis_rules (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_category  VARCHAR(30),
    symptom_code     VARCHAR(60)  NOT NULL,
    symptom_label    VARCHAR(150) NOT NULL,
    repair_category  VARCHAR(30)  NOT NULL,
    weight           INT          NOT NULL,
    keywords         VARCHAR(300),
    created_at       DATETIME(6)  NOT NULL,
    updated_at       DATETIME(6)  NOT NULL
);
CREATE INDEX idx_rules_symptom ON diagnosis_rules (symptom_code);

CREATE TABLE notifications (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipient_id  BIGINT       NOT NULL,
    title         VARCHAR(150) NOT NULL,
    message       VARCHAR(500) NOT NULL,
    link          VARCHAR(200),
    is_read       BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    CONSTRAINT fk_notif_user FOREIGN KEY (recipient_id) REFERENCES users (id) ON DELETE CASCADE
);
CREATE INDEX idx_notif_recipient ON notifications (recipient_id, is_read);
