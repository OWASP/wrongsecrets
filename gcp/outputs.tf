output "region" {
  value       = var.region
  description = "GCloud Region"
}

output "project_id" {
  value       = var.project_id
  description = "GCloud Project ID"
}

output "kubernetes_cluster_name" {
  value       = google_container_cluster.gke.name
  description = "GKE Cluster Name"
}

output "kubernetes_cluster_host" {
  value       = google_container_cluster.gke.endpoint
  description = "GKE Cluster Host"
}

output "gke_config" {
  value       = "gcloud container clusters get-credentials --project ${var.project_id} --zone ${var.region} ${var.cluster_name}"
  description = "config string for the cluster credentials"
}

output "challenge78_backup_key_object_url" {
  value       = module.challenge78_backup.backup_key_object_url
  description = "Unauthenticated URL for the challenge 78 backup key"
}

output "challenge78_backup_key" {
  value       = module.challenge78_backup.backup_key
  description = "ed25519 private key uploaded for challenge 78"
  sensitive   = true
}
