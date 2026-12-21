locals {
  bucket_name = var.bucket_name == null ? "backupchallenge-${var.project_id}" : var.bucket_name
}

resource "tls_private_key" "backup" {
  algorithm = "ED25519"
}

resource "google_storage_bucket" "backup" {
  name                        = local.bucket_name
  location                    = var.location
  uniform_bucket_level_access = true
  public_access_prevention    = "inherited"
}

resource "google_storage_bucket_object" "backup_key" {
  name         = var.object_key
  bucket       = google_storage_bucket.backup.name
  content      = tls_private_key.backup.private_key_openssh
  content_type = "text/plain"
}

resource "google_storage_bucket_iam_member" "public_read_backup_key" {
  bucket = google_storage_bucket.backup.name
  role   = "roles/storage.objectViewer"
  member = "allUsers"

  condition {
    title       = "Read only the challenge key"
    description = "Allow anonymous reads of this object without granting bucket listing."
    expression  = "resource.name == \"projects/_/buckets/${google_storage_bucket.backup.name}/objects/${var.object_key}\""
  }
}
