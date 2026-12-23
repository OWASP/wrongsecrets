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

Apply generates an ed25519 private key and uploads that value. The key is not stored in git.

The Azure environment Terraform root (`azure/`) also provisions this storage account and blob. Its output `challenge78_backup_key_object_url` contains the exact URL. The account name is `backupchallenge` plus the first 9 hexadecimal characters of the SHA-1 hash of the subscription id. `challenge78_backup_key` is the private key and is marked sensitive. `scripts/install-challenge78-key.sh` copies that output into the Kubernetes secret `challenge78-backup-key` before the application starts.

## Cleanup

```bash
terraform destroy -var="storage_account_name=YOUR_UNIQUE_ACCOUNT_NAME"
```
