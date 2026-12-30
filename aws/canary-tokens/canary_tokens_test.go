package test

import (
	"fmt"
	"strings"
	"testing"
	"time"

	"github.com/gruntwork-io/terratest/modules/logger"
	"github.com/gruntwork-io/terratest/modules/random"
	"github.com/gruntwork-io/terratest/modules/retry"
	"github.com/gruntwork-io/terratest/modules/shell"
	"github.com/gruntwork-io/terratest/modules/terraform"
)

const region = "eu-west-1"

// TestTerraformCanaryTokensAWS deploys the optional canary key setup, uses the
// canary key the way someone who found it would (sts get-caller-identity, which
// works even with a deny-all policy), and waits for the CloudWatch alarm to fire.
// It needs the AWS CLI on the PATH and credentials for the target account
// (for example AWS_PROFILE). CloudTrail delivery to CloudWatch Logs usually takes
// 5 to 15 minutes, so run it with: go test -timeout 60m
func TestTerraformCanaryTokensAWS(t *testing.T) {
	t.Parallel()

	namePrefix := fmt.Sprintf("wrongsecrets-canary-%s", strings.ToLower(random.UniqueId()))

	terraformOptions := terraform.WithDefaultRetryableErrors(t, &terraform.Options{
		TerraformDir: ".",
		Vars: map[string]interface{}{
			"region":      region,
			"name_prefix": namePrefix,
			"tags": map[string]string{
				"Environment": "test",
				"Application": "wrongsecrets",
				"CreatedBy":   "Terratest",
			},
		},
	})

	defer terraform.Destroy(t, terraformOptions)
	terraform.InitAndApply(t, terraformOptions)

	userName := terraform.Output(t, terraformOptions, "canary_user_name")
	accessKeyID := terraform.Output(t, terraformOptions, "canary_access_key_id")
	// Read the secret without logging it.
	quietOptions := *terraformOptions
	quietOptions.Logger = logger.Discard
	secretAccessKey := terraform.Output(t, &quietOptions, "canary_secret_access_key")
	alarmName := terraform.Output(t, terraformOptions, "alarm_name")

	if !strings.HasPrefix(accessKeyID, "AKIA") {
		t.Fatalf("expected a long-term access key ID starting with AKIA, got %q", accessKeyID)
	}
	if secretAccessKey == "" {
		t.Fatal("expected a canary secret access key output")
	}

	// Use the canary key with none of the caller's own credentials in the
	// environment. The key is passed through Env, not Args, so that it is not
	// written to the test log.
	useCanary := shell.Command{
		Command: "env",
		Args: []string{
			"-u", "AWS_PROFILE", "-u", "AWS_DEFAULT_PROFILE", "-u", "AWS_SESSION_TOKEN",
			"aws", "sts", "get-caller-identity", "--output", "json",
		},
		Env: map[string]string{
			"AWS_ACCESS_KEY_ID":     accessKeyID,
			"AWS_SECRET_ACCESS_KEY": secretAccessKey,
			"AWS_REGION":            region,
		},
		Logger: logger.Discard,
	}
	// New access keys can take a few seconds to become valid.
	identity := retry.DoWithRetry(t, "use the canary key", 12, 10*time.Second, func() (string, error) {
		return shell.RunCommandAndGetOutputE(t, useCanary)
	})
	if !strings.Contains(identity, userName) {
		t.Fatalf("expected get-caller-identity to report canary user %q, got %s", userName, identity)
	}

	// Wait for CloudTrail -> CloudWatch Logs -> metric filter -> alarm. A new
	// trail can take a few minutes before it delivers events, so keep using the
	// key while waiting instead of relying on the first call alone.
	alarmState := shell.Command{
		Command: "aws",
		Args: []string{
			"cloudwatch", "describe-alarms",
			"--region", region,
			"--alarm-names", alarmName,
			"--query", "MetricAlarms[0].StateValue",
			"--output", "text",
		},
	}
	retry.DoWithRetry(t, "wait for the canary alarm to fire", 60, 30*time.Second, func() (string, error) {
		if _, err := shell.RunCommandAndGetOutputE(t, useCanary); err != nil {
			return "", err
		}
		state, err := shell.RunCommandAndGetOutputE(t, alarmState)
		if err != nil {
			return "", err
		}
		state = strings.TrimSpace(state)
		if state != "ALARM" {
			return "", fmt.Errorf("alarm %s is in state %s, waiting for ALARM", alarmName, state)
		}
		return state, nil
	})
}
