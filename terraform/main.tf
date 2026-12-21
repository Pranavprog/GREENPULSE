# =============================================================================
# GREENPULSE Local Docker Infrastructure Provisioning (Terraform)
# Provisions isolated Docker network, MySQL database, Backend API, and Frontend
# with explicit GreenOps memory limits — zero paid cloud account required.
# =============================================================================

resource "docker_network" "greenpulse_net" {
  name = "greenpulse-${var.environment}-net"
}

resource "docker_volume" "mysql_data" {
  name = "greenpulse-${var.environment}-mysql-data"
}

resource "docker_image" "mysql" {
  name         = "mysql:8.0"
  keep_locally = true
}

resource "docker_container" "mysql" {
  name    = "greenpulse-mysql-${var.environment}"
  image   = docker_image.mysql.image_id
  restart = "unless-stopped"
  memory  = var.mysql_memory_mb

  env = [
    "MYSQL_ROOT_PASSWORD=${var.mysql_root_password}",
    "MYSQL_DATABASE=greenpulse",
    "MYSQL_USER=greenpulse_user",
    "MYSQL_PASSWORD=${var.mysql_password}"
  ]

  ports {
    internal = 3306
    external = var.environment == "dev" ? 3307 : 3308
  }

  volumes {
    volume_name    = docker_volume.mysql_data.name
    container_path = "/var/lib/mysql"
  }

  networks_advanced {
    name = docker_network.greenpulse_net.name
  }

  labels {
    label = "greenpulse.environment"
    value = var.environment
  }
  labels {
    label = "greenpulse.managed_by"
    value = "terraform"
  }
}

resource "docker_container" "backend" {
  name    = "greenpulse-backend-${var.environment}"
  image   = "greenpulse/backend:${var.image_tag}"
  restart = "unless-stopped"
  memory  = var.backend_memory_mb

  depends_on = [docker_container.mysql]

  env = [
    "SPRING_PROFILES_ACTIVE=mysql",
    "SPRING_DATASOURCE_URL=jdbc:mysql://greenpulse-mysql-${var.environment}:3306/greenpulse?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
    "SPRING_DATASOURCE_USERNAME=greenpulse_user",
    "SPRING_DATASOURCE_PASSWORD=${var.mysql_password}",
    "GREENPULSE_JWT_SECRET=${var.jwt_secret}",
    "GREENPULSE_DEFAULT_REGION=${var.carbon_region}"
  ]

  ports {
    internal = 8080
    external = var.environment == "dev" ? 8081 : 8082
  }

  networks_advanced {
    name = docker_network.greenpulse_net.name
  }

  labels {
    label = "greenpulse.environment"
    value = var.environment
  }
  labels {
    label = "greenpulse.service"
    value = "backend"
  }
}

resource "docker_container" "frontend" {
  name    = "greenpulse-frontend-${var.environment}"
  image   = "greenpulse/frontend:${var.image_tag}"
  restart = "unless-stopped"
  memory  = var.frontend_memory_mb

  depends_on = [docker_container.backend]

  ports {
    internal = 80
    external = var.environment == "dev" ? 3005 : 3006
  }

  networks_advanced {
    name = docker_network.greenpulse_net.name
  }

  labels {
    label = "greenpulse.environment"
    value = var.environment
  }
  labels {
    label = "greenpulse.service"
    value = "frontend"
  }
}
