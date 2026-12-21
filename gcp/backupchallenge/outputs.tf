output "bucket_name" {
  description = "Name of the backup bucket"
  value       = google_storage_bucket.backup.name
}

output "backup_key_object_url" {
  description = "Unauthenticated HTTPS URL for the challenge key"
  value       = "https://storage.googleapis.com/${google_storage_bucket.backup.name}/${var.object_key}"
}

output "backup_key" {
  description = "ed25519 private key uploaded to the backup object"
  value       = tls_private_key.backup.private_key_openssh
  sensitive   = true
}
