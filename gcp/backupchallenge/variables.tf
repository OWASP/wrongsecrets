variable "project_id" {
  description = "Google Cloud project that owns the backup bucket"
  type        = string
}

variable "location" {
  description = "Location for the backup bucket"
  type        = string
  default     = "EU"
}

variable "bucket_name" {
  description = "Optional globally unique name for the backup bucket"
  type        = string
  default     = null
}

variable "object_key" {
  description = "Name of the object containing the challenge key"
  type        = string
  default     = "backups/id_ed25519"
}
