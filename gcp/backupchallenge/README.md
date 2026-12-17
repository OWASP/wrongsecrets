# Backup challenge bucket (challenge 78)

This folder creates a Google Cloud Storage bucket and uploads the dedicated, non-production key used by challenge 78. Anonymous access is conditionally granted only to that object; bucket listing and writes remain unavailable to anonymous users.

## Requirements

- Terraform CLI
- Google Cloud credentials with permission to create buckets, objects, and IAM bindings
- A Google Cloud project where public access prevention does not prohibit public object access

## Usage

```bash
cd gcp/backupchallenge
terraform init
terraform apply -var="project_id=YOUR_PROJECT_ID"
```

By default, the bucket is named `backupchallenge-YOUR_PROJECT_ID`. To choose another globally unique name, also pass `-var="bucket_name=YOUR_UNIQUE_BUCKET"`.

The object URL is available with:

```bash
terraform output -raw backup_key_object_url
```

The GCP environment Terraform root (`gcp/`) also provisions this bucket and object. Its output `challenge78_backup_key_object_url` contains the exact URL.

Set `CHALLENGE78_BACKUP_KEY` to the contents of `../../aws/backupchallenge/ed25519_backup_key` for the application. The key must not be hardcoded in Java source.

## Cleanup

```bash
terraform destroy -var="project_id=YOUR_PROJECT_ID"
```

The object-level IAM condition is limited to the configured key object. Project-level public access prevention can override this binding and must allow public access for the exercise to work.
