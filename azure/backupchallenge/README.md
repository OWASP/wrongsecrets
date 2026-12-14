# Backup challenge blob (challenge 78)

This folder creates an Azure Storage account and uploads the dedicated, non-production key used by challenge 78. The container allows anonymous reads of blobs but does not allow anonymous container listing or writes.

## Requirements

- Terraform CLI
- Azure credentials with permission to create a resource group, storage account, container, and blob
- An unused globally unique storage account name

## Usage

```bash
cd azure/backupchallenge
terraform init
terraform apply -var="storage_account_name=YOUR_UNIQUE_ACCOUNT_NAME"
```

The object URL is available with:

```bash
terraform output -raw backup_key_object_url
```

The Azure environment Terraform root (`azure/`) also provisions this storage account and blob. Its output `challenge78_backup_key_object_url` contains the exact URL; the account name is derived from the active subscription ID.

Set `CHALLENGE78_BACKUP_KEY` to the contents of `../../aws/backupchallenge/ed25519_backup_key` for the application. The key must not be hardcoded in Java source.

## Cleanup

```bash
terraform destroy -var="storage_account_name=YOUR_UNIQUE_ACCOUNT_NAME"
```
