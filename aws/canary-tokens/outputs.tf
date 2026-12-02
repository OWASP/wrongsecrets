output "canary_user_name" {
  description = "Name of the IAM user that owns the canary access key"
  value       = aws_iam_user.canary.name
}

output "canary_access_key_id" {
  description = "Access key ID of the canary key. Plant it together with the secret wherever you want to detect leaks."
  value       = aws_iam_access_key.canary.id
}

output "canary_secret_access_key" {
  description = "Secret access key of the canary key"
  value       = aws_iam_access_key.canary.secret
  sensitive   = true
}

output "alarm_name" {
  description = "Name of the CloudWatch alarm that fires when the canary key is used"
  value       = aws_cloudwatch_metric_alarm.canary_key_used.alarm_name
}

output "sns_topic_arn" {
  description = "ARN of the SNS topic that receives canary alerts"
  value       = aws_sns_topic.canary_alerts.arn
}

output "cloudtrail_name" {
  description = "Name of the CloudTrail trail used for detection"
  value       = aws_cloudtrail.canary.name
}

output "log_group_name" {
  description = "Name of the CloudWatch log group that receives the CloudTrail events"
  value       = aws_cloudwatch_log_group.trail.name
}
