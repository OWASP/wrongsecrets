variable "region" {
  description = "The AWS region to use. The trail is multi-region, so key use in any region is still detected."
  type        = string
  default     = "eu-west-1"
}

variable "name_prefix" {
  description = "Prefix for the names of all resources created by this setup"
  type        = string
  default     = "wrongsecrets-canary"
}

variable "alert_email" {
  description = "Email address to subscribe to the canary alert topic. Leave empty to create the topic without a subscription. AWS sends a confirmation email that must be accepted before alerts arrive."
  type        = string
  default     = ""
}

variable "log_retention_days" {
  description = "Number of days to keep the CloudTrail events in CloudWatch Logs"
  type        = number
  default     = 7
}

variable "tags" {
  description = "List of tags to apply to resources"
  type        = map(string)
  default = {
    "Application" = "wrongsecrets"
  }
}
