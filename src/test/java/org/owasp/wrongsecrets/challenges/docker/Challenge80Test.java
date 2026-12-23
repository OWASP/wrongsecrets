package org.owasp.wrongsecrets.challenges.docker;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.owasp.wrongsecrets.Challenges;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class Challenge80Test {

  private static final String EXPECTED_SECRET = "reused-nonce-leaks-the-secret";

  @Autowired private Challenges challenges;

  @Test
  void spoilerShouldRecoverTheSecretFromTheReusedNonce() {
    var challenge = new Challenge80();

    assertThat(challenge.spoiler().solution()).isEqualTo(EXPECTED_SECRET);
    assertThat(challenge.answerCorrect(EXPECTED_SECRET)).isTrue();
  }

  @Test
  void incorrectAnswersShouldNotSolveChallenge() {
    var challenge = new Challenge80();

    assertThat(challenge.answerCorrect("wrong answer")).isFalse();
    assertThat(challenge.answerCorrect("")).isFalse();
    assertThat(challenge.answerCorrect(Challenge80.KNOWN_PLAINTEXT)).isFalse();
    assertThat(challenge.answerCorrect(Challenge80.MESSAGE_B)).isFalse();
  }

  @Test
  void bothMessagesShouldReuseTheSameNonceAndHideTheKey() throws Exception {
    byte[] messageA = Base64.getDecoder().decode(Challenge80.MESSAGE_A);
    byte[] messageB = Base64.getDecoder().decode(Challenge80.MESSAGE_B);

    assertThat(messageA).startsWith(Arrays.copyOf(messageB, Challenge80.NONCE_LENGTH));
    assertThat(messageA)
        .hasSize(Challenge80.NONCE_LENGTH + EXPECTED_SECRET.length() + Challenge80.TAG_LENGTH);

    var source =
        Files.readString(
            Path.of("src/main/java/org/owasp/wrongsecrets/challenges/docker/Challenge80.java"));
    assertThat(source).doesNotContain("SecretKeySpec").doesNotContain("AES/GCM");
  }

  @Test
  void challenge80ShouldBeRegisteredAndSolveable() {
    var definition = challenges.findByShortName("challenge-80");

    assertThat(definition).isPresent();
    var challenge = challenges.getChallenge(definition.get()).getFirst();

    assertThat(challenge).isInstanceOf(Challenge80.class);
    assertThat(challenge.answerCorrect(EXPECTED_SECRET)).isTrue();
  }
}
