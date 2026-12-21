output "network_name" {
  description = "Provisioned GREENPULSE Docker network"
  value       = docker_network.greenpulse_net.name
}

output "mysql_container_name" {
  description = "Provisioned MySQL container name"
  value       = docker_container.mysql.name
}

output "backend_container_name" {
  description = "Provisioned GREENPULSE Backend container name"
  value       = docker_container.backend.name
}

output "frontend_container_name" {
  description = "Provisioned GREENPULSE Frontend container name"
  value       = docker_container.frontend.name
}

output "carbon_region" {
  description = "Configured carbon estimation grid region"
  value       = var.carbon_region
}
