provider "aws" {
  region = var.region

  default_tags {
    tags = var.tags
  }
}

data "aws_caller_identity" "current" {}

data "aws_partition" "current" {}

locals {
  account_id  = data.aws_caller_identity.current.account_id
  partition   = data.aws_partition.current.partition
  trail_name  = "${var.name_prefix}-trail"
  bucket_name = lower("${var.name_prefix}-trail-${local.account_id}-${var.region}")
}

# -----------------------------------------------------------------------------
# The canary: an IAM user with no permissions and an access key.
# Anyone who finds and tries the key can only learn that it exists; every call
# they make is logged and raises an alert.
# -----------------------------------------------------------------------------

resource "aws_iam_user" "canary" {
  # checkov:skip=CKV_AWS_273:The canary must be an IAM user with a long-term access key; that is what leaks look like.
  name = "${var.name_prefix}-user"
  path = "/wrongsecrets-canary/"
}

data "aws_iam_policy_document" "deny_all" {
  statement {
    sid       = "DenyEverything"
    effect    = "Deny"
    actions   = ["*"]
    resources = ["*"]
  }
}

resource "aws_iam_user_policy" "deny_all" {
  # checkov:skip=CKV_AWS_40:The policy only denies; it is attached directly so the canary user can never inherit permissions from a group.
  name   = "${var.name_prefix}-deny-all"
  user   = aws_iam_user.canary.name
  policy = data.aws_iam_policy_document.deny_all.json
}

resource "aws_iam_access_key" "canary" {
  user = aws_iam_user.canary.name
}

# -----------------------------------------------------------------------------
# Detection: a multi-region CloudTrail trail sends management events (read and
# write, including sts:GetCallerIdentity) to CloudWatch Logs. A metric filter
# counts events made with the canary key, and an alarm publishes to SNS.
# -----------------------------------------------------------------------------

resource "aws_s3_bucket" "trail" {
  bucket        = local.bucket_name
  force_destroy = true
}

resource "aws_s3_bucket_public_access_block" "trail" {
  bucket                  = aws_s3_bucket.trail.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "trail" {
  bucket = aws_s3_bucket.trail.id
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "trail" {
  bucket = aws_s3_bucket.trail.id

  rule {
    id     = "expire-trail-logs"
    status = "Enabled"

    filter {}

    expiration {
      days = var.log_retention_days
    }
  }
}

data "aws_iam_policy_document" "trail_bucket" {
  statement {
    sid       = "AWSCloudTrailAclCheck"
    effect    = "Allow"
    actions   = ["s3:GetBucketAcl"]
    resources = [aws_s3_bucket.trail.arn]
    principals {
      type        = "Service"
      identifiers = ["cloudtrail.amazonaws.com"]
    }
    condition {
      test     = "StringEquals"
      variable = "aws:SourceArn"
      values   = ["arn:${local.partition}:cloudtrail:${var.region}:${local.account_id}:trail/${local.trail_name}"]
    }
  }

  statement {
    sid       = "AWSCloudTrailWrite"
    effect    = "Allow"
    actions   = ["s3:PutObject"]
    resources = ["${aws_s3_bucket.trail.arn}/AWSLogs/${local.account_id}/*"]
    principals {
      type        = "Service"
      identifiers = ["cloudtrail.amazonaws.com"]
    }
    condition {
      test     = "StringEquals"
      variable = "s3:x-amz-acl"
      values   = ["bucket-owner-full-control"]
    }
    condition {
      test     = "StringEquals"
      variable = "aws:SourceArn"
      values   = ["arn:${local.partition}:cloudtrail:${var.region}:${local.account_id}:trail/${local.trail_name}"]
    }
  }

  statement {
    sid       = "DenyInsecureTransport"
    effect    = "Deny"
    actions   = ["s3:*"]
    resources = [aws_s3_bucket.trail.arn, "${aws_s3_bucket.trail.arn}/*"]
    principals {
      type        = "*"
      identifiers = ["*"]
    }
    condition {
      test     = "Bool"
      variable = "aws:SecureTransport"
      values   = ["false"]
    }
  }
}

resource "aws_s3_bucket_policy" "trail" {
  bucket = aws_s3_bucket.trail.id
  policy = data.aws_iam_policy_document.trail_bucket.json

  depends_on = [aws_s3_bucket_public_access_block.trail]
}

resource "aws_cloudwatch_log_group" "trail" {
  name              = "/wrongsecrets/${var.name_prefix}/cloudtrail"
  retention_in_days = var.log_retention_days
}

data "aws_iam_policy_document" "cloudtrail_assume" {
  statement {
    effect  = "Allow"
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["cloudtrail.amazonaws.com"]
    }
    condition {
      test     = "StringEquals"
      variable = "aws:SourceArn"
      values   = ["arn:${local.partition}:cloudtrail:${var.region}:${local.account_id}:trail/${local.trail_name}"]
    }
  }
}

resource "aws_iam_role" "cloudtrail_to_logs" {
  name               = "${var.name_prefix}-cloudtrail-to-logs"
  assume_role_policy = data.aws_iam_policy_document.cloudtrail_assume.json
}

data "aws_iam_policy_document" "cloudtrail_to_logs" {
  statement {
    effect    = "Allow"
    actions   = ["logs:CreateLogStream", "logs:PutLogEvents"]
    resources = ["${aws_cloudwatch_log_group.trail.arn}:log-stream:*"]
  }
}

resource "aws_iam_role_policy" "cloudtrail_to_logs" {
  name   = "${var.name_prefix}-cloudtrail-to-logs"
  role   = aws_iam_role.cloudtrail_to_logs.id
  policy = data.aws_iam_policy_document.cloudtrail_to_logs.json
}

resource "aws_cloudtrail" "canary" {
  name                          = local.trail_name
  s3_bucket_name                = aws_s3_bucket.trail.id
  is_multi_region_trail         = true
  include_global_service_events = true
  enable_log_file_validation    = true
  cloud_watch_logs_group_arn    = "${aws_cloudwatch_log_group.trail.arn}:*"
  cloud_watch_logs_role_arn     = aws_iam_role.cloudtrail_to_logs.arn

  event_selector {
    read_write_type           = "All"
    include_management_events = true
  }

  depends_on = [aws_s3_bucket_policy.trail, aws_iam_role_policy.cloudtrail_to_logs]
}

resource "aws_cloudwatch_log_metric_filter" "canary_key_used" {
  name           = "${var.name_prefix}-key-used"
  log_group_name = aws_cloudwatch_log_group.trail.name
  pattern        = "{ $.userIdentity.accessKeyId = \"${aws_iam_access_key.canary.id}\" }"

  metric_transformation {
    name          = "${var.name_prefix}-key-used"
    namespace     = "WrongSecrets/Canary"
    value         = "1"
    default_value = "0"
  }
}

# The topic is not encrypted with the AWS managed SNS key on purpose: CloudWatch
# alarms cannot publish to topics encrypted with alias/aws/sns.
resource "aws_sns_topic" "canary_alerts" {
  name = "${var.name_prefix}-alerts"
}

resource "aws_sns_topic_subscription" "email" {
  count     = var.alert_email == "" ? 0 : 1
  topic_arn = aws_sns_topic.canary_alerts.arn
  protocol  = "email"
  endpoint  = var.alert_email
}

resource "aws_cloudwatch_metric_alarm" "canary_key_used" {
  alarm_name          = "${var.name_prefix}-key-used"
  alarm_description   = "The WrongSecrets canary access key ${aws_iam_access_key.canary.id} (user ${aws_iam_user.canary.name}) was used."
  namespace           = aws_cloudwatch_log_metric_filter.canary_key_used.metric_transformation[0].namespace
  metric_name         = aws_cloudwatch_log_metric_filter.canary_key_used.metric_transformation[0].name
  statistic           = "Sum"
  period              = 60
  evaluation_periods  = 1
  threshold           = 1
  comparison_operator = "GreaterThanOrEqualToThreshold"
  treat_missing_data  = "notBreaching"
  alarm_actions       = [aws_sns_topic.canary_alerts.arn]
}
