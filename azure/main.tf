terraform {
  # For shared state:
  # Set the resource group in the backend configuration below, then uncomment and apply!
  # Note that you probably already create a resource group. Don't forget to set that correctly in this file.
  # backend "azurerm" {
  #   resource_group_name  = "owasp-wrongsecrets"
  #   storage_account_name = "YOUR_ACCOUNT_NAME_HERE"
  #   container_name       = "tfstate"
  #   key                  = "terraform.tfstate"
  # }
}

data "http" "ip" {
  url = "http://ipecho.net/plain"
}

provider "azurerm" {
  features {
    key_vault {
      purge_soft_delete_on_destroy          = false
      recover_soft_deleted_key_vaults       = true
      purge_soft_deleted_secrets_on_destroy = false
      purge_soft_deleted_keys_on_destroy    = false
      recover_soft_deleted_secrets          = false
    }
  }
  #requieres to export ARM_SUBSCRIPTION_ID=00000000-xxxx-xxxx-xxxx-xxxxxxxxxxxx
  # subscription_id = "00000000-xxxx-xxxx-xxxx-xxxxxxxxxxxx"

  resource_provider_registrations = "none"
}

data "azurerm_client_config" "current" {}

locals {
  challenge78_storage_account_name = "backupchallenge${substr(sha1(data.azurerm_client_config.current.subscription_id), 0, 9)}"
}

# If you're using an existing resource group, modify this part.
# Note that you'll need to find/replace references to "arurerm_resource_group.default" to "data.azurerm_resource_group.default"
# data "azurerm_resource_group" "default" {
#   name = "owasp-wrongsecrets"
# }

# If you're using an existing resource group, comment this.
resource "azurerm_resource_group" "default" {
  name     = "owasp-wrongsecrets"
  location = var.region
}


resource "azurerm_kubernetes_cluster" "cluster" {
  name                = var.cluster_name
  location            = azurerm_resource_group.default.location
  resource_group_name = azurerm_resource_group.default.name
  dns_prefix          = "wrongsecrets"

  kubernetes_version = var.cluster_version

  api_server_access_profile {
    authorized_ip_ranges = ["${data.http.ip.response_body}/32"]
  }

  network_profile {
    network_plugin = "azure"
  }

  default_node_pool {
    name       = "default"
    node_count = 1
    vm_size    = "Standard_A4m_v2"
  }

  identity {
    type = "SystemAssigned"
  }

  role_based_access_control_enabled = true
}

module "challenge78_backup" {
  source = "./backupchallenge"

  resource_group_name  = "wrongsecrets-challenge78"
  storage_account_name = local.challenge78_storage_account_name
  location             = var.region
}
