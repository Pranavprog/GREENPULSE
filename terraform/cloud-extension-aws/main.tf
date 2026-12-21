# Optional Cloud Provisioning Extension (AWS ECS Fargate + RDS MySQL Blueprint)
# Demonstrates how GREENPULSE Terraform modules extend from local Docker to low-carbon cloud regions (e.g., eu-north-1 / us-west-2).

terraform {
  required_version = ">= 1.6.0"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.70"
    }
  }
}

variable "aws_region" {
  description = "Prefer lower-carbon AWS regions such as eu-north-1 (Stockholm) or us-west-2 (Oregon)"
  type        = string
  default     = "eu-north-1"
}

provider "aws" {
  region = var.aws_region
}

resource "aws_ecs_cluster" "greenpulse" {
  name = "greenpulse-sustainability-cluster"

  setting {
    name  = "containerInsights"
    value = "enabled"
  }

  tags = {
    Project     = "GREENPULSE"
    ManagedBy   = "Terraform"
    GreenOpsTag = "carbon-aware-region"
  }
}

output "ecs_cluster_arn" {
  value = aws_ecs_cluster.greenpulse.arn
}
