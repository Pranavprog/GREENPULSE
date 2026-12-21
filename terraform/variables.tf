variable "docker_host" {
  description = "Docker Engine endpoint (npipe:////./pipe/docker_engine on Windows Docker Desktop or unix:///var/run/docker.sock on Linux)"
  type        = string
  default     = "npipe:////./pipe/docker_engine"
}

variable "environment" {
  description = "Deployment environment (dev, test, staging, prod)"
  type        = string
  default     = "dev"
}

variable "image_tag" {
  description = "Container image tag for GREENPULSE backend and frontend"
  type        = string
  default     = "latest"
}

variable "backend_memory_mb" {
  description = "Right-sized memory limit (MB) for GREENPULSE backend container"
  type        = number
  default     = 1024
}

variable "frontend_memory_mb" {
  description = "Right-sized memory limit (MB) for GREENPULSE frontend container"
  type        = number
  default     = 256
}

variable "mysql_memory_mb" {
  description = "Memory limit (MB) for MySQL database container"
  type        = number
  default     = 768
}

variable "mysql_root_password" {
  description = "MySQL root password (inject via TF_VAR_mysql_root_password, never hardcode in prod)"
  type        = string
  sensitive   = true
  default     = "greenpulse_root_dev"
}

variable "mysql_password" {
  description = "MySQL application user password (inject via TF_VAR_mysql_password)"
  type        = string
  sensitive   = true
  default     = "greenpulse_pass_dev"
}

variable "jwt_secret" {
  description = "JWT signing secret (min 32 bytes; inject via TF_VAR_jwt_secret)"
  type        = string
  sensitive   = true
  default     = "greenpulse-dev-secret-key-change-in-production-min-32-bytes-2026"
}

variable "carbon_region" {
  description = "Grid region code for GREENPULSE carbon estimation"
  type        = string
  default     = "IN-SOUTH"
}
