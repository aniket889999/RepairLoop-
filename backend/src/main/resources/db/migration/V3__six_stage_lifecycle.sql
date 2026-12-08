-- Six-stage repair lifecycle, cost estimator, stored diagnosis results and technician assignments.

-- 1. Platform cost estimate stored on the request (calculated before the customer confirms)
ALTER TABLE repair_requests ADD COLUMN estimated_part_id BIGINT NULL;
ALTER TABLE repair_requests ADD COLUMN estimated_parts_cost DECIMAL(12,2) NULL;
ALTER TABLE repair_requests ADD COLUMN estimated_labour_cost DECIMAL(12,2) NULL;
ALTER TABLE repair_requests ADD COLUMN estimated_additional_cost DECIMAL(12,2) NULL;
ALTER TABLE repair_requests ADD COLUMN estimated_total_cost DECIMAL(12,2) NULL;
ALTER TABLE repair_requests ADD CONSTRAINT fk_rr_estimated_part FOREIGN KEY (estimated_part_id) REFERENCES parts (id);

-- 2. Quotations carry additional charges and the technician's inspection findings
ALTER TABLE repair_estimates ADD COLUMN additional_charges DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE repair_estimates ADD COLUMN additional_charges_note VARCHAR(300) NULL;
ALTER TABLE repair_estimates ADD COLUMN inspection_findings VARCHAR(1000) NULL;

-- 3. Ranked diagnosis findings, saved when the request is submitted
CREATE TABLE diagnosis_results (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    repair_request_id  BIGINT        NOT NULL,
    rank_no            INT           NOT NULL,
    repair_category    VARCHAR(30)   NOT NULL,
    confidence         INT           NOT NULL,
    score              DOUBLE        NOT NULL,
    evidence           VARCHAR(1000) NOT NULL,
    created_at         DATETIME(6)   NOT NULL,
    updated_at         DATETIME(6)   NOT NULL,
    CONSTRAINT uk_diagnosis_rank UNIQUE (repair_request_id, rank_no),
    CONSTRAINT fk_diag_request FOREIGN KEY (repair_request_id) REFERENCES repair_requests (id) ON DELETE CASCADE
);

-- 4. Who handled the job, including declined or released assignments
CREATE TABLE technician_assignments (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    repair_request_id  BIGINT        NOT NULL,
    technician_id      BIGINT        NOT NULL,
    assigned_by_id     BIGINT        NULL,
    status             VARCHAR(20)   NOT NULL,
    match_score        DOUBLE        NULL,
    estimated_cost     DECIMAL(12,2) NULL,
    note               VARCHAR(500)  NULL,
    ended_at           DATETIME(6)   NULL,
    created_at         DATETIME(6)   NOT NULL,
    updated_at         DATETIME(6)   NOT NULL,
    CONSTRAINT fk_assign_request FOREIGN KEY (repair_request_id) REFERENCES repair_requests (id),
    CONSTRAINT fk_assign_technician FOREIGN KEY (technician_id) REFERENCES technicians (id),
    CONSTRAINT fk_assign_user FOREIGN KEY (assigned_by_id) REFERENCES users (id)
);
CREATE INDEX idx_assign_technician_status ON technician_assignments (technician_id, status);

-- 5. Map statuses of the earlier bidding flow onto the six stages
UPDATE repair_estimates SET status = 'EXPIRED'
 WHERE status = 'PENDING'
   AND repair_request_id IN (SELECT id FROM repair_requests WHERE status IN ('DIAGNOSED', 'ESTIMATE_PROVIDED'));
UPDATE repair_requests SET status = 'SUBMITTED' WHERE status IN ('DIAGNOSED', 'ESTIMATE_PROVIDED');
UPDATE repair_requests SET status = 'IN_PROGRESS' WHERE status = 'ESTIMATE_APPROVED';
UPDATE repair_tracking SET to_status = 'SUBMITTED' WHERE to_status = 'DIAGNOSED';
UPDATE repair_tracking SET from_status = 'SUBMITTED' WHERE from_status = 'DIAGNOSED';
UPDATE repair_tracking SET to_status = 'QUOTATION_PROVIDED' WHERE to_status = 'ESTIMATE_PROVIDED';
UPDATE repair_tracking SET from_status = 'QUOTATION_PROVIDED' WHERE from_status = 'ESTIMATE_PROVIDED';
UPDATE repair_tracking SET to_status = 'TECHNICIAN_ASSIGNED' WHERE to_status = 'ESTIMATE_APPROVED';
UPDATE repair_tracking SET from_status = 'TECHNICIAN_ASSIGNED' WHERE from_status = 'ESTIMATE_APPROVED';

-- Existing assignments become history rows
INSERT INTO technician_assignments (repair_request_id, technician_id, status, created_at, updated_at, ended_at)
SELECT id, assigned_technician_id,
       CASE status WHEN 'COMPLETED' THEN 'COMPLETED' WHEN 'CANCELLED' THEN 'CANCELLED' ELSE 'ACTIVE' END,
       created_at, updated_at, CASE WHEN status IN ('COMPLETED', 'CANCELLED') THEN updated_at END
  FROM repair_requests WHERE assigned_technician_id IS NOT NULL;
