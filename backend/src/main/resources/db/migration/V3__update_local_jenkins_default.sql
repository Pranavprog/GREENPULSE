-- =============================================================================
-- GREENPULSE Flyway V3: Point default local Jenkins URL to port 8080 & clear stale errors
-- =============================================================================

UPDATE integration_configs
SET endpoint_url = 'http://localhost:8080',
    last_error = NULL
WHERE integration_key = 'JENKINS'
  AND endpoint_url = 'http://localhost:8085';

UPDATE integration_configs
SET last_error = NULL
WHERE last_error LIKE '%getsockopt%'
   OR last_error LIKE '%CreateProcess%';

