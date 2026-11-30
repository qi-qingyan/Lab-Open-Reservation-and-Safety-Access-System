-- 实验室开放预约与安全准入系统 数据库结构（MySQL 8.0 / H2 MySQL 模式通用）

CREATE TABLE IF NOT EXISTS t_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    real_name VARCHAR(64) NOT NULL,
    role VARCHAR(16) NOT NULL,
    dept VARCHAR(64),
    credit_score INT NOT NULL DEFAULT 100,
    status TINYINT NOT NULL DEFAULT 1,
    deleted TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME
);

CREATE TABLE IF NOT EXISTS t_lab (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(64) NOT NULL,
    location VARCHAR(64) NOT NULL,
    capacity INT NOT NULL DEFAULT 20,
    open_from VARCHAR(8) NOT NULL DEFAULT '08:00',
    open_to VARCHAR(8) NOT NULL DEFAULT '22:00',
    risk_level TINYINT NOT NULL DEFAULT 1,
    need_exam TINYINT NOT NULL DEFAULT 0,
    active TINYINT NOT NULL DEFAULT 1,
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS t_equipment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    lab_id BIGINT NOT NULL,
    name VARCHAR(64) NOT NULL,
    model VARCHAR(64),
    total_qty INT NOT NULL DEFAULT 1,
    status VARCHAR(16) NOT NULL DEFAULT 'NORMAL'
);

CREATE TABLE IF NOT EXISTS t_exam_question (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    question VARCHAR(255) NOT NULL,
    options VARCHAR(1024) NOT NULL,
    answer VARCHAR(8) NOT NULL,
    risk_level TINYINT NOT NULL DEFAULT 2
);

CREATE TABLE IF NOT EXISTS t_exam_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    lab_id BIGINT NOT NULL,
    score INT NOT NULL,
    passed TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME
);

CREATE TABLE IF NOT EXISTS t_access_permit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    lab_id BIGINT NOT NULL,
    permit_no VARCHAR(32) NOT NULL UNIQUE,
    status VARCHAR(16) NOT NULL DEFAULT 'VALID',
    expire_at DATETIME,
    created_at DATETIME
);

CREATE TABLE IF NOT EXISTS t_reservation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    lab_id BIGINT NOT NULL,
    equipment_id BIGINT,
    reserve_date VARCHAR(16) NOT NULL,
    start_time VARCHAR(8) NOT NULL,
    end_time VARCHAR(8) NOT NULL,
    purpose VARCHAR(255),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    approver_id BIGINT,
    approved_at DATETIME,
    created_at DATETIME
);

CREATE TABLE IF NOT EXISTS t_usage_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reservation_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    lab_id BIGINT NOT NULL,
    checkin_at DATETIME,
    checkout_at DATETIME,
    minutes INT,
    overtime TINYINT NOT NULL DEFAULT 0,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN'
);

CREATE TABLE IF NOT EXISTS t_fault_report (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    lab_id BIGINT NOT NULL,
    equipment_id BIGINT,
    user_id BIGINT NOT NULL,
    description VARCHAR(500) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    handle_note VARCHAR(500),
    created_at DATETIME,
    handled_at DATETIME
);

CREATE TABLE IF NOT EXISTS t_credit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    delta INT NOT NULL,
    reason VARCHAR(255),
    created_at DATETIME
);
CREATE TABLE IF NOT EXISTS t_access_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    permit_no VARCHAR(32),
    user_id BIGINT,
    lab_id BIGINT,
    reservation_id BIGINT,
    action VARCHAR(16) NOT NULL,
    allowed TINYINT NOT NULL DEFAULT 0,
    reason VARCHAR(255),
    gate_key VARCHAR(64),
    at DATETIME
);
CREATE TABLE IF NOT EXISTS t_audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    actor VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    target VARCHAR(128),
    detail VARCHAR(500),
    ip VARCHAR(64),
    at DATETIME
);