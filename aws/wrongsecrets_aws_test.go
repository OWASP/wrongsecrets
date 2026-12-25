package test

import (
	"fmt"
	"io"
	"log"
	"net/http"
	"os"
	"os/exec"
	"strings"
	"testing"
	"time"

	http_helper "github.com/gruntwork-io/terratest/modules/http-helper"

	"github.com/gruntwork-io/terratest/modules/terraform"
)

var START_SCRIPT = "./k8s-vault-aws-start.sh"
var LB_SCRIPT = "./k8s-aws-alb-script.sh"
var LB_CLEANUP_SCRIPT = "./k8s-aws-alb-script-cleanup.sh"

func TestTerraformWrongSecretsAWS(t *testing.T) {
	t.Parallel()

	// Construct the terraform options with default retryable errors to handle the most common
	// retryable errors in terraform testing.
	terraformOptions := terraform.WithDefaultRetryableErrors(t, &terraform.Options{
		// The path to where our Terraform code is located
		TerraformDir: ".",
		Vars: map[string]interface{}{
			"region": "eu-west-1",
			"tags": map[string]string{
				"Environment": "test",
				"Application": "wrongsecrets",
				"CreatedBy":   "Terratest",
			},
		},
	})

	// At the end of the test, run `terraform destroy` to clean up any resources that were created.
	// Also run the cleanup script to remove the ALB resources (note defer is in reverse order!)
	cleanupCommand := []string{LB_CLEANUP_SCRIPT}
	defer terraform.Destroy(t, terraformOptions)
	defer time.Sleep(time.Duration(30) * time.Second)
	defer log.Printf("Setup completed, now waiting 30 seconds to get all settled in")
	defer execute(LB_CLEANUP_SCRIPT, cleanupCommand)

	// Run `terraform init` and `terraform apply`. Fail the test if there are any errors.
	terraform.InitAndApply(t, terraformOptions)
	expectedKey := terraform.Output(t, terraformOptions, "challenge78_backup_key")
	objectURL := terraform.Output(t, terraformOptions, "challenge78_backup_key_object_url")
	assertChallenge78BackupKey(t, objectURL, strings.TrimSuffix(objectURL, "/backups/id_ed25519")+"/", expectedKey)

	// Run `terraform output` to get the endpoint of the cluster
	// wrongsecretsClusterEndpoint := terraform.Output(t, terraformOptions, "cluster_endpoint")

	command := []string{START_SCRIPT}
	execute(START_SCRIPT, command)
	log.Printf("Setup completed, now waiting 40 seconds to get all settled in")
	time.Sleep(time.Duration(40) * time.Second)

	// Make an HTTP request to the instance and make sure we get back a 200 OK with the body "Hello, World!"
	challenge7 := fmt.Sprintf("http://%s:8080/%s", "localhost", "spoil/challenge-7")
	challenge9 := fmt.Sprintf("http://%s:8080/%s", "localhost", "spoil/challenge-9")
	challenge10 := fmt.Sprintf("http://%s:8080/%s", "localhost", "spoil/challenge-10")
	challenge11 := fmt.Sprintf("http://%s:8080/%s", "localhost", "spoil/challenge-11")
	challenge47 := fmt.Sprintf("http://%s:8080/%s", "localhost", "spoil/challenge-47")
	main := fmt.Sprintf("http://%s:8080", "localhost")

	// Make sure all challenges are enabled
	http_helper.HttpGetWithCustomValidation(t, main, nil, validateChallengesEnabled)

	// Make an HTTP request to the instance and make sure we get back a 200 OK and don't see expected string. Retries for a while.
	http_helper.HttpGetWithRetryWithCustomValidation(t, challenge7, nil, 30, 8*time.Second, validateCloudChallengeResponse)
	http_helper.HttpGetWithRetryWithCustomValidation(t, challenge9, nil, 30, 8*time.Second, validateCloudChallengeResponse)
	http_helper.HttpGetWithRetryWithCustomValidation(t, challenge10, nil, 30, 8*time.Second, validateCloudChallengeResponse)
	http_helper.HttpGetWithRetryWithCustomValidation(t, challenge11, nil, 30, 8*time.Second, validateCloudChallengeResponse)
	http_helper.HttpGetWithRetryWithCustomValidation(t, challenge47, nil, 30, 8*time.Second, validateCloudChallengeResponse)
	http_helper.HttpGetWithRetryWithCustomValidation(t, "http://localhost:8080/spoil/challenge-78", nil, 30, 8*time.Second, validateChallenge78Spoiler(expectedKey))
}

func assertChallenge78BackupKey(t *testing.T, objectURL, listingURL, expectedKey string) {
	t.Helper()

	client := &http.Client{Timeout: 30 * time.Second}
	response, err := client.Get(objectURL)
	if err != nil {
		t.Fatalf("Could not anonymously download the challenge 78 key: %v", err)
	}
	defer response.Body.Close()

	actual, err := io.ReadAll(response.Body)
	if err != nil {
		t.Fatalf("Could not read the challenge 78 key response: %v", err)
	}
	if response.StatusCode != http.StatusOK {
		t.Fatalf("Expected anonymous key download to return 200, got %d: %s", response.StatusCode, actual)
	}

	if string(actual) != expectedKey {
		t.Fatal("Anonymous object contents do not match the generated challenge 78 key")
	}

	listingResponse, err := client.Get(listingURL)
	if err != nil {
		t.Fatalf("Could not check anonymous listing access: %v", err)
	}
	defer listingResponse.Body.Close()
	if listingResponse.StatusCode >= http.StatusOK && listingResponse.StatusCode < http.StatusMultipleChoices {
		t.Fatalf("Expected anonymous bucket listing to be denied, got %d", listingResponse.StatusCode)
	}
}

func validateChallenge78Spoiler(expectedKey string) func(int, string) bool {
	return func(statusCode int, body string) bool {
		if statusCode != http.StatusOK {
			return false
		}
		if strings.Contains(body, "if_you_see_this_please_configure_Challenge78_for_your_cloud") {
			log.Printf("challenge 78 is still the unconfigured placeholder")
			return false
		}
		if !strings.Contains(stripWhitespace(body), stripWhitespace(expectedKey)) {
			log.Printf("spoil/challenge-78 does not contain the generated backup key")
			return false
		}
		return true
	}
}

func stripWhitespace(value string) string {
	return strings.NewReplacer("\r", "", "\n", "", "\t", "", " ", "").Replace(value)
}

func validateCloudChallengeResponse(statusCode int, body string) bool {
	// body should not contain if_you_see_this_please_use_AWS_Setup
	if strings.Contains(body, "if_you_see_this_please_use_AWS_Setup") {
		log.Printf("Found if_you_see_this_please_use_AWS_Setup in response body")
		return false
	}
	// body should not contain please_use_supported_cloud_env
	if strings.Contains(body, "please_use_supported_cloud_env") {
		log.Printf("Found please_use_supported_cloud_env in response body")
		return false
	}
	// body should not contain if_you_see_this_please_use_k8s
	if strings.Contains(body, "if_you_see_this_please_use_k8s") {
		log.Printf("Found if_you_see_this_please_use_k8s in response body")
		return false
	}
	// body should not contain if_you_see_this_please_use_K8S_and_Vault
	if strings.Contains(body, "if_you_see_this_please_use_K8S_and_Vault") {
		log.Printf("Found if_you_see_this_please_use_K8S_and_Vault in response body")
		return false
	}
	return statusCode == 200
}

func validateChallengesEnabled(statusCode int, body string) bool {
	// body should not contain class="disabled"
	if strings.Contains(body, "class=\"disabled\"") {
		log.Printf("Found class=\"disabled\" in response body")
		return false
	}

	return statusCode == 200
}

func execute(script string, command []string) (bool, error) {

	cmd := &exec.Cmd{
		Path:   script,
		Args:   command,
		Stdout: os.Stdout,
		Stderr: os.Stderr,
	}

	err := cmd.Start()
	if err != nil {
		return false, err
	}

	err = cmd.Wait()
	if err != nil {
		return false, err
	}

	return true, nil
}
