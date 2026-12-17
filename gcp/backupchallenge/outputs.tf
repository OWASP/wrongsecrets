output "bucket_name" {
  description = "Name of the backup bucket"
  value       = google_storage_bucket.backup.name
}

output "backup_key_object_url" {
  description = "Unauthenticated HTTPS URL for the challenge key"
  value       = "https://storage.googleapis.com/${google_storage_bucket.backup.name}/${var.object_key}"
}
