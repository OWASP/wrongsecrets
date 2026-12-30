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
## Requirements

| Name | Version |
|------|---------|
| <a name="requirement_terraform"></a> [terraform](#requirement\_terraform) | ~> 1.6, >= 1.6 |
| <a name="requirement_aws"></a> [aws](#requirement\_aws) | ~> 6.34 |

## Providers

| Name | Version |
|------|---------|
| <a name="provider_aws"></a> [aws](#provider\_aws) | ~> 6.34 |

## Modules

No modules.

## Resources

| Name | Type |
|------|------|
| [aws_cloudtrail.canary](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/cloudtrail) | resource |
| [aws_cloudwatch_log_group.trail](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/cloudwatch_log_group) | resource |
| [aws_cloudwatch_log_metric_filter.canary_key_used](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/cloudwatch_log_metric_filter) | resource |
| [aws_cloudwatch_metric_alarm.canary_key_used](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/cloudwatch_metric_alarm) | resource |
| [aws_iam_access_key.canary](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/iam_access_key) | resource |
| [aws_iam_role.cloudtrail_to_logs](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/iam_role) | resource |
| [aws_iam_role_policy.cloudtrail_to_logs](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/iam_role_policy) | resource |
| [aws_iam_user.canary](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/iam_user) | resource |
| [aws_iam_user_policy.deny_all](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/iam_user_policy) | resource |
| [aws_s3_bucket.trail](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/s3_bucket) | resource |
| [aws_s3_bucket_lifecycle_configuration.trail](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/s3_bucket_lifecycle_configuration) | resource |
| [aws_s3_bucket_policy.trail](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/s3_bucket_policy) | resource |
| [aws_s3_bucket_public_access_block.trail](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/s3_bucket_public_access_block) | resource |
| [aws_s3_bucket_server_side_encryption_configuration.trail](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/s3_bucket_server_side_encryption_configuration) | resource |
| [aws_sns_topic.canary_alerts](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/sns_topic) | resource |
| [aws_sns_topic_subscription.email](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/sns_topic_subscription) | resource |
| [aws_caller_identity.current](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/data-sources/caller_identity) | data source |
| [aws_iam_policy_document.cloudtrail_assume](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/data-sources/iam_policy_document) | data source |
| [aws_iam_policy_document.cloudtrail_to_logs](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/data-sources/iam_policy_document) | data source |
| [aws_iam_policy_document.deny_all](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/data-sources/iam_policy_document) | data source |
| [aws_iam_policy_document.trail_bucket](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/data-sources/iam_policy_document) | data source |
| [aws_partition.current](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/data-sources/partition) | data source |

## Inputs

| Name | Description | Type | Default | Required |
|------|-------------|------|---------|:--------:|
| <a name="input_alert_email"></a> [alert\_email](#input\_alert\_email) | Email address to subscribe to the canary alert topic. Leave empty to create the topic without a subscription. AWS sends a confirmation email that must be accepted before alerts arrive. | `string` | `""` | no |
| <a name="input_log_retention_days"></a> [log\_retention\_days](#input\_log\_retention\_days) | Number of days to keep the CloudTrail events in CloudWatch Logs | `number` | `7` | no |
| <a name="input_name_prefix"></a> [name\_prefix](#input\_name\_prefix) | Prefix for the names of all resources created by this setup | `string` | `"wrongsecrets-canary"` | no |
| <a name="input_region"></a> [region](#input\_region) | The AWS region to use. The trail is multi-region, so key use in any region is still detected. | `string` | `"eu-west-1"` | no |
| <a name="input_tags"></a> [tags](#input\_tags) | List of tags to apply to resources | `map(string)` | <pre>{<br/>  "Application": "wrongsecrets"<br/>}</pre> | no |

## Outputs

| Name | Description |
|------|-------------|
| <a name="output_alarm_name"></a> [alarm\_name](#output\_alarm\_name) | Name of the CloudWatch alarm that fires when the canary key is used |
| <a name="output_canary_access_key_id"></a> [canary\_access\_key\_id](#output\_canary\_access\_key\_id) | Access key ID of the canary key. Plant it together with the secret wherever you want to detect leaks. |
| <a name="output_canary_secret_access_key"></a> [canary\_secret\_access\_key](#output\_canary\_secret\_access\_key) | Secret access key of the canary key |
| <a name="output_canary_user_name"></a> [canary\_user\_name](#output\_canary\_user\_name) | Name of the IAM user that owns the canary access key |
| <a name="output_cloudtrail_name"></a> [cloudtrail\_name](#output\_cloudtrail\_name) | Name of the CloudTrail trail used for detection |
| <a name="output_log_group_name"></a> [log\_group\_name](#output\_log\_group\_name) | Name of the CloudWatch log group that receives the CloudTrail events |
| <a name="output_sns_topic_arn"></a> [sns\_topic\_arn](#output\_sns\_topic\_arn) | ARN of the SNS topic that receives canary alerts |
<!-- END_TF_DOCS -->
