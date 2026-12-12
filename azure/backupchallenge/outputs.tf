output "storage_account_name" {
  description = "Name of the backup storage account"
  value       = azurerm_storage_account.backup.name
}

output "backup_key_object_url" {
  description = "Unauthenticated HTTPS URL for the challenge key"
  value       = "https://${azurerm_storage_account.backup.name}.blob.core.windows.net/${azurerm_storage_container.backup.name}/${var.object_key}"
}
