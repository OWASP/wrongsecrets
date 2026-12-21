#!/usr/bin/env bash
# Publish the challenge 78 private key into the cluster.
# Terraform generates the key and uploads that same value to object storage.
# Source this from a cloud root (aws/, gcp/, or azure/) after terraform apply,
# and before the secret-challenge deployment is applied.
# This file is sourced, so a successful run must not call exit.

key_file="$(umask 077 && mktemp)" || {
  echo "Could not create a temporary file for the challenge 78 key" >&2
  exit 1
}
if ! terraform output -raw challenge78_backup_key >"${key_file}"; then
  echo "Could not read terraform output challenge78_backup_key. Apply this cloud root first." >&2
  rm -f "${key_file}"
  exit 1
fi
if [ ! -s "${key_file}" ]; then
  echo "terraform output challenge78_backup_key is empty" >&2
  rm -f "${key_file}"
  exit 1
fi

if ! (
  set -o pipefail
  kubectl create secret generic challenge78-backup-key \
    --from-file=CHALLENGE78_BACKUP_KEY="${key_file}" \
    --dry-run=client -o yaml | kubectl apply -f -
); then
  echo "Could not install the challenge78-backup-key secret" >&2
  rm -f "${key_file}"
  exit 1
fi
rm -f "${key_file}"
