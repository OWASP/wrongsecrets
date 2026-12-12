locals {
  key_file = "${path.module}/../../aws/backupchallenge/ed25519_backup_key"
}

resource "azurerm_resource_group" "challenge78" {
  name     = var.resource_group_name
  location = var.location
}

resource "azurerm_storage_account" "backup" {
  name                     = var.storage_account_name
  resource_group_name      = azurerm_resource_group.challenge78.name
  location                 = azurerm_resource_group.challenge78.location
  account_tier             = "Standard"
  account_replication_type = "LRS"
  account_kind             = "StorageV2"
  min_tls_version          = "TLS1_2"

  allow_nested_items_to_be_public = true
}

resource "azurerm_storage_container" "backup" {
  name                  = var.container_name
  storage_account_id    = azurerm_storage_account.backup.id
  container_access_type = "blob"
}

resource "azurerm_storage_blob" "backup_key" {
  name                   = var.object_key
  storage_account_name   = azurerm_storage_account.backup.name
  storage_container_name = azurerm_storage_container.backup.name
  type                   = "Block"
  source                 = local.key_file
  content_type           = "application/octet-stream"
}
