-- =============================================================================
-- GREENPULSE Normalized MySQL 8.0 Database Schema
-- Product: GREENPULSE — Build Smarter. Deploy Greener.
-- Flyway Migration V1: Core Entities, Foreign Keys, Indexes & Timestamps
-- =============================================================================

CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(80) NOT NULL UNIQUE,
    email VARCHAR(160) NOT NULL UNIQUE,
    full_name VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(40) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_users_role ON users(role);

CREATE TABLE applications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE,
    code VARCHAR(60) NOT NULL UNIQUE,
    description TEXT,
    owner_team VARCHAR(100) NOT NULL,
    tech_stack VARCHAR(160),
    criticality VARCHAR(30) NOT NULL DEFAULT 'STANDARD',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE repositories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    git_url VARCHAR(255) NOT NULL,
    default_branch VARCHAR(80) NOT NULL DEFAULT 'main',
    provider VARCHAR(40) NOT NULL DEFAULT 'GITHUB',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_repo_app FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE
);
CREATE INDEX idx_repositories_app ON repositories(application_id);

CREATE TABLE carbon_methodology_configs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    version VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    cpu_idle_watts_per_vcpu DOUBLE NOT NULL,
    cpu_max_watts_per_vcpu DOUBLE NOT NULL,
    memory_watts_per_gb DOUBLE NOT NULL,
    default_pue DOUBLE NOT NULL,
    include_pue BOOLEAN NOT NULL DEFAULT TRUE,
    default_region VARCHAR(40) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by VARCHAR(80),
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE carbon_intensity_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    region_code VARCHAR(40) NOT NULL,
    region_name VARCHAR(120) NOT NULL,
    intensity_gco2_per_kwh DOUBLE NOT NULL,
    grid_source VARCHAR(120) NOT NULL,
    renewable_percent DOUBLE NOT NULL,
    window_label VARCHAR(80),
    is_low_carbon_window BOOLEAN NOT NULL DEFAULT FALSE,
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_ci_region_time ON carbon_intensity_records(region_code, recorded_at);

CREATE TABLE jenkins_builds (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    repository_id BIGINT,
    job_name VARCHAR(140) NOT NULL,
    build_number INT NOT NULL,
    branch VARCHAR(100) NOT NULL,
    commit_hash VARCHAR(64) NOT NULL,
    triggered_by VARCHAR(80) NOT NULL,
    status VARCHAR(30) NOT NULL,
    data_source VARCHAR(30) NOT NULL DEFAULT 'LOCAL_DEV_MODE',
    started_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP,
    duration_seconds BIGINT NOT NULL DEFAULT 0,
    avg_cpu_percent DOUBLE,
    avg_memory_mb DOUBLE,
    allocated_vcpus DOUBLE NOT NULL DEFAULT 2.0,
    allocated_memory_gb DOUBLE NOT NULL DEFAULT 4.0,
    estimated_energy_kwh DOUBLE NOT NULL DEFAULT 0.0,
    estimated_carbon_gco2e DOUBLE NOT NULL DEFAULT 0.0,
    cached_dependencies_used BOOLEAN NOT NULL DEFAULT TRUE,
    log_excerpt TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_build_app FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_build_repo FOREIGN KEY (repository_id) REFERENCES repositories(id) ON DELETE SET NULL
);
CREATE INDEX idx_builds_app_started ON jenkins_builds(application_id, started_at);
CREATE INDEX idx_builds_status ON jenkins_builds(status);

CREATE TABLE pipeline_stages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    build_id BIGINT NOT NULL,
    stage_order INT NOT NULL,
    stage_name VARCHAR(120) NOT NULL,
    status VARCHAR(30) NOT NULL,
    duration_seconds BIGINT NOT NULL DEFAULT 0,
    cpu_percent DOUBLE,
    memory_mb DOUBLE,
    estimated_energy_kwh DOUBLE NOT NULL DEFAULT 0.0,
    estimated_carbon_gco2e DOUBLE NOT NULL DEFAULT 0.0,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    CONSTRAINT fk_stage_build FOREIGN KEY (build_id) REFERENCES jenkins_builds(id) ON DELETE CASCADE
);
CREATE INDEX idx_stages_build ON pipeline_stages(build_id, stage_order);

CREATE TABLE docker_containers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT,
    container_id VARCHAR(100) NOT NULL UNIQUE,
    container_name VARCHAR(140) NOT NULL,
    image VARCHAR(200) NOT NULL,
    environment_type VARCHAR(30) NOT NULL DEFAULT 'DEVELOPMENT',
    status VARCHAR(30) NOT NULL,
    data_source VARCHAR(30) NOT NULL DEFAULT 'LOCAL_DEV_MODE',
    cpu_usage_percent DOUBLE NOT NULL DEFAULT 0.0,
    allocated_vcpus DOUBLE NOT NULL DEFAULT 1.0,
    memory_usage_mb DOUBLE NOT NULL DEFAULT 0.0,
    memory_limit_mb DOUBLE NOT NULL DEFAULT 512.0,
    network_rx_mb DOUBLE NOT NULL DEFAULT 0.0,
    network_tx_mb DOUBLE NOT NULL DEFAULT 0.0,
    block_read_mb DOUBLE NOT NULL DEFAULT 0.0,
    block_write_mb DOUBLE NOT NULL DEFAULT 0.0,
    uptime_seconds BIGINT NOT NULL DEFAULT 0,
    is_production BOOLEAN NOT NULL DEFAULT FALSE,
    last_synced_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_container_app FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE SET NULL
);
CREATE INDEX idx_containers_app ON docker_containers(application_id);
CREATE INDEX idx_containers_status ON docker_containers(status);

CREATE TABLE resource_metrics (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT,
    container_id BIGINT,
    build_id BIGINT,
    metric_source VARCHAR(40) NOT NULL,
    cpu_utilization_percent DOUBLE NOT NULL,
    memory_usage_mb DOUBLE NOT NULL,
    memory_limit_mb DOUBLE NOT NULL,
    network_io_mb DOUBLE NOT NULL DEFAULT 0.0,
    block_io_mb DOUBLE NOT NULL DEFAULT 0.0,
    runtime_seconds BIGINT NOT NULL DEFAULT 60,
    measured_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rm_app FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE SET NULL,
    CONSTRAINT fk_rm_container FOREIGN KEY (container_id) REFERENCES docker_containers(id) ON DELETE CASCADE,
    CONSTRAINT fk_rm_build FOREIGN KEY (build_id) REFERENCES jenkins_builds(id) ON DELETE CASCADE
);
CREATE INDEX idx_rm_measured_at ON resource_metrics(measured_at);
CREATE INDEX idx_rm_app ON resource_metrics(application_id, measured_at);

CREATE TABLE energy_estimates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT,
    source_type VARCHAR(40) NOT NULL,
    source_ref_id BIGINT,
    methodology_version VARCHAR(40) NOT NULL,
    cpu_power_watts DOUBLE NOT NULL,
    memory_power_watts DOUBLE NOT NULL,
    base_average_power_watts DOUBLE NOT NULL,
    pue_factor DOUBLE NOT NULL,
    pue_applied BOOLEAN NOT NULL DEFAULT TRUE,
    total_average_power_watts DOUBLE NOT NULL,
    runtime_hours DOUBLE NOT NULL,
    electricity_kwh DOUBLE NOT NULL,
    assumptions_json TEXT NOT NULL,
    calculated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ee_app FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE SET NULL
);
CREATE INDEX idx_ee_app_time ON energy_estimates(application_id, calculated_at);
CREATE INDEX idx_ee_source ON energy_estimates(source_type, source_ref_id);

CREATE TABLE carbon_estimates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT,
    energy_estimate_id BIGINT NOT NULL,
    source_type VARCHAR(40) NOT NULL,
    source_ref_id BIGINT,
    region_code VARCHAR(40) NOT NULL,
    carbon_intensity_gco2_per_kwh DOUBLE NOT NULL,
    electricity_kwh DOUBLE NOT NULL,
    carbon_emissions_gco2e DOUBLE NOT NULL,
    methodology_version VARCHAR(40) NOT NULL,
    inputs_json TEXT NOT NULL,
    estimated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ce_app FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE SET NULL,
    CONSTRAINT fk_ce_energy FOREIGN KEY (energy_estimate_id) REFERENCES energy_estimates(id) ON DELETE CASCADE
);
CREATE INDEX idx_ce_app_time ON carbon_estimates(application_id, estimated_at);
CREATE INDEX idx_ce_source ON carbon_estimates(source_type, source_ref_id);

CREATE TABLE infrastructure_environments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    environment_type VARCHAR(30) NOT NULL,
    region_code VARCHAR(40) NOT NULL,
    terraform_workspace VARCHAR(80) NOT NULL,
    terraform_config_path VARCHAR(200) NOT NULL,
    allocated_vcpus DOUBLE NOT NULL,
    allocated_memory_gb DOUBLE NOT NULL,
    container_replicas INT NOT NULL DEFAULT 1,
    auto_scale_eligible BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    last_provisioned_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_env_app FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE
);
CREATE INDEX idx_env_app_type ON infrastructure_environments(application_id, environment_type);

CREATE TABLE deployments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    environment_id BIGINT NOT NULL,
    version_tag VARCHAR(60) NOT NULL,
    previous_version_tag VARCHAR(60),
    docker_image VARCHAR(220) NOT NULL,
    deployment_type VARCHAR(40) NOT NULL DEFAULT 'STANDARD',
    is_urgent_or_security_patch BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(30) NOT NULL,
    approval_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    approved_by VARCHAR(80),
    deployed_by VARCHAR(80) NOT NULL,
    health_check_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    terraform_plan_summary TEXT,
    terraform_applied BOOLEAN NOT NULL DEFAULT FALSE,
    carbon_intensity_at_deploy DOUBLE NOT NULL DEFAULT 0.0,
    recommended_window VARCHAR(500),
    carbon_window_deferred BOOLEAN NOT NULL DEFAULT FALSE,
    estimated_energy_kwh DOUBLE NOT NULL DEFAULT 0.0,
    estimated_carbon_gco2e DOUBLE NOT NULL DEFAULT 0.0,
    rollback_of_deployment_id BIGINT,
    notes TEXT,
    deployed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_dep_app FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_dep_env FOREIGN KEY (environment_id) REFERENCES infrastructure_environments(id) ON DELETE CASCADE,
    CONSTRAINT fk_dep_rollback FOREIGN KEY (rollback_of_deployment_id) REFERENCES deployments(id) ON DELETE SET NULL
);
CREATE INDEX idx_dep_app_created ON deployments(application_id, created_at);
CREATE INDEX idx_dep_status ON deployments(status);

CREATE TABLE optimization_recommendations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT,
    rule_code VARCHAR(60) NOT NULL,
    category VARCHAR(60) NOT NULL,
    title VARCHAR(180) NOT NULL,
    identified_problem TEXT NOT NULL,
    affected_resource VARCHAR(160) NOT NULL,
    affected_resource_type VARCHAR(40) NOT NULL,
    affected_resource_id BIGINT,
    current_configuration VARCHAR(255) NOT NULL,
    recommended_configuration VARCHAR(255) NOT NULL,
    expected_resource_impact VARCHAR(255) NOT NULL,
    estimated_energy_savings_kwh_monthly DOUBLE NOT NULL DEFAULT 0.0,
    estimated_carbon_savings_gco2e_monthly DOUBLE NOT NULL DEFAULT 0.0,
    risk_level VARCHAR(20) NOT NULL,
    explanation TEXT NOT NULL,
    approval_status VARCHAR(30) NOT NULL DEFAULT 'PENDING_APPROVAL',
    reviewed_by VARCHAR(80),
    reviewed_at TIMESTAMP,
    rejection_reason VARCHAR(255),
    is_production_resource BOOLEAN NOT NULL DEFAULT FALSE,
    baseline_workload_units DOUBLE NOT NULL DEFAULT 1.0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_opt_app FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE SET NULL
);
CREATE INDEX idx_opt_status ON optimization_recommendations(approval_status);
CREATE INDEX idx_opt_app ON optimization_recommendations(application_id);

CREATE TABLE optimization_actions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recommendation_id BIGINT NOT NULL,
    action_type VARCHAR(60) NOT NULL,
    execution_mode VARCHAR(40) NOT NULL,
    status VARCHAR(30) NOT NULL,
    executed_by VARCHAR(80) NOT NULL,
    before_cpu_percent DOUBLE,
    after_cpu_percent DOUBLE,
    before_memory_mb DOUBLE,
    after_memory_mb DOUBLE,
    before_energy_kwh DOUBLE NOT NULL DEFAULT 0.0,
    after_energy_kwh DOUBLE NOT NULL DEFAULT 0.0,
    before_carbon_gco2e DOUBLE NOT NULL DEFAULT 0.0,
    after_carbon_gco2e DOUBLE NOT NULL DEFAULT 0.0,
    workload_normalization_factor DOUBLE NOT NULL DEFAULT 1.0,
    estimated_avoided_gco2e DOUBLE NOT NULL DEFAULT 0.0,
    execution_output TEXT,
    executed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_oa_rec FOREIGN KEY (recommendation_id) REFERENCES optimization_recommendations(id) ON DELETE CASCADE
);
CREATE INDEX idx_oa_rec ON optimization_actions(recommendation_id);

CREATE TABLE release_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    version_tag VARCHAR(60) NOT NULL,
    commit_hash VARCHAR(64) NOT NULL,
    avg_cpu_percent DOUBLE NOT NULL,
    avg_memory_mb DOUBLE NOT NULL,
    avg_response_time_ms DOUBLE NOT NULL,
    p95_response_time_ms DOUBLE NOT NULL,
    error_rate_percent DOUBLE NOT NULL,
    availability_percent DOUBLE NOT NULL DEFAULT 99.9,
    build_duration_seconds BIGINT NOT NULL,
    requests_per_second DOUBLE NOT NULL DEFAULT 100.0,
    estimated_energy_kwh_per_1k_req DOUBLE NOT NULL,
    estimated_carbon_gco2e_per_1k_req DOUBLE NOT NULL,
    build_estimated_carbon_gco2e DOUBLE NOT NULL,
    released_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rel_app FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE
);
CREATE INDEX idx_rel_app ON release_records(application_id, released_at);

CREATE TABLE slack_notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_type VARCHAR(60) NOT NULL,
    channel VARCHAR(80) NOT NULL,
    title VARCHAR(180) NOT NULL,
    message_body TEXT NOT NULL,
    severity VARCHAR(20) NOT NULL DEFAULT 'INFO',
    delivery_status VARCHAR(30) NOT NULL,
    http_status_code INT,
    error_message VARCHAR(255),
    sent_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_slack_sent ON slack_notifications(sent_at);

CREATE TABLE audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(80) NOT NULL,
    user_role VARCHAR(40) NOT NULL,
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_id VARCHAR(80),
    details TEXT,
    ip_address VARCHAR(64),
    outcome VARCHAR(30) NOT NULL DEFAULT 'SUCCESS',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_audit_time ON audit_logs(created_at);
CREATE INDEX idx_audit_user ON audit_logs(username);

CREATE TABLE integration_configs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    integration_key VARCHAR(40) NOT NULL UNIQUE,
    display_name VARCHAR(100) NOT NULL,
    endpoint_url VARCHAR(255),
    username VARCHAR(100),
    secret_configured BOOLEAN NOT NULL DEFAULT FALSE,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    connection_status VARCHAR(30) NOT NULL DEFAULT 'NOT_CONFIGURED',
    mode VARCHAR(30) NOT NULL DEFAULT 'LOCAL_DEV_MODE',
    last_checked_at TIMESTAMP,
    last_error VARCHAR(255),
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
