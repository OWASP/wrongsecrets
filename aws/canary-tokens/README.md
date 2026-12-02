# Optional: AWS canary access keys

This is an optional, standalone Terraform setup. It creates a low-value AWS access key that you can plant
anywhere you want to learn whether secrets leak: a workshop repository, a container image, a CI variable,
a wiki page. The key has no permissions. If someone finds it and tries it, you get an alert.

It does not depend on the main `aws` setup and is not tied to a challenge.

## What it creates

- An IAM user under the path `/wrongsecrets-canary/` with an explicit deny-all policy, and an access key for it.
  A caller can still run `aws sts get-caller-identity` with the key (AWS allows that call even when everything
  is denied), which is usually the first thing an attacker tries.
- A multi-region CloudTrail trail that records read and write management events, with an S3 bucket for the
  log files and a CloudWatch Logs group.
- A CloudWatch Logs metric filter that matches any event made with the canary key, and a CloudWatch alarm on it.
- An SNS topic that the alarm publishes to, with an optional email subscription.

## Cost

The trail sends all management events in the account to CloudWatch Logs, so you pay CloudWatch Logs ingestion
for those events. If the account already has a trail, this one is an additional copy of management events,
which CloudTrail also charges for. Logs are kept for `log_retention_days` (7 by default) in both CloudWatch
Logs and S3. Destroy the setup when the workshop is over.

## Usage

1. Make sure you are logged in to the AWS account you want to use, for example with `export AWS_PROFILE=<your-profile>`.
2. Apply it, optionally with an email address for alerts:

   ```shell
   terraform init
   terraform apply -var 'alert_email=you@example.com'
   ```

   If you set `alert_email`, confirm the subscription in the email that AWS sends you.
3. Get the canary key and plant it where you want to detect a leak:

   ```shell
   terraform output canary_access_key_id
   terraform output -raw canary_secret_access_key
   ```

## Test it

Use the key like an attacker would:

```shell
AWS_PROFILE= AWS_ACCESS_KEY_ID=<canary key id> AWS_SECRET_ACCESS_KEY=<canary secret> aws sts get-caller-identity
```

After CloudTrail delivers the event to CloudWatch Logs (usually 5 to 15 minutes), the alarm named in
`terraform output alarm_name` goes to `ALARM` and the SNS topic sends the alert.

## Clean it up

```shell
terraform destroy
```

## Running Terratest

`canary_tokens_test.go` deploys this setup in `eu-west-1`, uses the canary key, waits for the alarm to fire,
and destroys everything again. You need Terraform, Go, the AWS CLI, and credentials for a test account.

```shell
export AWS_PROFILE=<your-profile>
go test -timeout 60m -run TestTerraformCanaryTokensAWS ./canary-tokens/
```

Run it from the `aws` folder, which holds the Go module.

## Terraform documentation

The documentation below is auto-generated to give insight on what's created via Terraform.

<!-- BEGIN_TF_DOCS -->
<!-- END_TF_DOCS -->
