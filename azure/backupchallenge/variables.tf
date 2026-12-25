variable "resource_group_name" {
  description = "Name of the resource group for challenge 78"
  type        = string
  default     = "wrongsecrets-challenge78"
}

variable "location" {
  description = "Azure region for the backup storage account"
  type        = string
  default     = "westeurope"
}

variable "storage_account_name" {
  description = "Globally unique lowercase name for the storage account"
  type        = string

  validation {
    condition     = can(regex("^[a-z0-9]{3,24}$", var.storage_account_name))
    error_message = "The storage account name must contain 3 to 24 lowercase letters or digits."
  }
}

variable "container_name" {
  description = "Name of the blob container holding the challenge key"
  type        = string
  default     = "backupchallenge"
}

variable "object_key" {
  description = "Name of the blob containing the challenge key"
  type        = string
  default     = "backups/id_ed25519"
}
