-- =============================================================================
-- GREENPULSE Flyway V2: Baseline Carbon Methodology, Grid Intensity Catalog & Integrations
-- =============================================================================

INSERT INTO carbon_methodology_configs (
    version, name, description,
    cpu_idle_watts_per_vcpu, cpu_max_watts_per_vcpu, memory_watts_per_gb,
    default_pue, include_pue, default_region, active, updated_by
) VALUES (
    'GP-EST-v1.0',
    'GreenPulse Linear-CPU & Memory Allocation Estimation Model (v1.0)',
    'Documented estimation model adapted from Cloud Carbon Footprint & Green Software Foundation SCI guidance. P_cpu = vCPU * (P_idle + (P_max - P_idle) * util); P_mem = GB * coeff_mem; Total_P = (P_cpu + P_mem) * PUE (when PUE applied, single application to avoid double-counting). Does not claim direct hardware wattmeter measurement.',
    1.15,
    4.20,
    0.392,
    1.58,
    TRUE,
    'IN-SOUTH',
    TRUE,
    'system'
);

INSERT INTO carbon_intensity_records (
    region_code, region_name, intensity_gco2_per_kwh, grid_source, renewable_percent, window_label, is_low_carbon_window, recorded_at
) VALUES
('IN-SOUTH', 'India South Grid (Daytime Solar Peak)', 485.0, 'CEA / Regional Grid Estimate', 41.0, '10:00-15:00 IST (Solar Peak)', TRUE, CURRENT_TIMESTAMP),
('IN-SOUTH', 'India South Grid (Evening Peak)', 708.0, 'CEA / Regional Grid Estimate', 18.0, '18:00-22:00 IST (Evening Peak)', FALSE, CURRENT_TIMESTAMP),
('US-WEST', 'US West (Oregon / Hydro-Wind)', 142.0, 'EIA / eGRID Reference', 74.0, 'Off-Peak Hydro Window', TRUE, CURRENT_TIMESTAMP),
('US-EAST', 'US East (Virginia)', 367.0, 'EIA / eGRID Reference', 32.0, 'Standard Grid Mix', FALSE, CURRENT_TIMESTAMP),
('EU-NORTH', 'EU North (Sweden / Hydro-Nuclear)', 45.0, 'ENTSO-E Reference', 92.0, 'Low-Carbon Continuous', TRUE, CURRENT_TIMESTAMP),
('EU-CENTRAL', 'EU Central (Frankfurt)', 338.0, 'ENTSO-E Reference', 48.0, 'Midday Wind/Solar Window', TRUE, CURRENT_TIMESTAMP),
('AP-EAST', 'Asia Pacific (Singapore)', 408.0, 'EMA Reference', 12.0, 'Natural Gas Baseline', FALSE, CURRENT_TIMESTAMP);

INSERT INTO integration_configs (
    integration_key, display_name, endpoint_url, username, secret_configured, enabled, connection_status, mode
) VALUES
('DOCKER', 'Docker Engine API', 'http://localhost:2375', NULL, FALSE, TRUE, 'PENDING_CHECK', 'LOCAL_DEV_MODE'),
('JENKINS', 'Jenkins CI/CD Server', 'http://localhost:8085', 'admin', FALSE, TRUE, 'PENDING_CHECK', 'LOCAL_DEV_MODE'),
('SLACK', 'Slack Webhook Notifications', '', NULL, FALSE, TRUE, 'NOT_CONFIGURED', 'LOCAL_DEV_MODE'),
('TERRAFORM', 'Terraform IaC CLI', '../terraform', NULL, FALSE, TRUE, 'PENDING_CHECK', 'LOCAL_DEV_MODE'),
('PROMETHEUS', 'Prometheus Metrics Exporter', '/actuator/prometheus', NULL, FALSE, TRUE, 'CONNECTED', 'LIVE');
