package org.owasp.wrongsecrets.challenges.docker;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.owasp.wrongsecrets.Challenges;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class Challenge81Test {

  private static final String FLIPPED =
      "Dx4tPEtaaXiHlqW0w9Lh9Fy7UDhc6dYhsCutwGoMZna0MgUJ9x9JnvPqpAU7rUnj";

  @Autowired private Challenges challenges;

  @Test
  void spoilerShouldBeTheCiphertextWithTheLastLetterFlipped() {
    var challenge = new Challenge81();

    assertThat(challenge.spoiler().solution()).isEqualTo(FLIPPED);
    assertThat(challenge.answerCorrect(FLIPPED)).isTrue();
  }

  @Test
  void incorrectAnswersShouldNotSolveChallenge() {
    var challenge = new Challenge81();

    assertThat(challenge.answerCorrect("wrong answer")).isFalse();
    assertThat(challenge.answerCorrect("")).isFalse();
    assertThat(challenge.answerCorrect("ENDS-WITH-CHAR-E")).isFalse();
    assertThat(challenge.answerCorrect(Challenge81.ORIGINAL)).isFalse();
  }

  @Test
  void onlyTheIvByteForTheLastLetterShouldChange() throws Exception {
    byte[] original = Base64.getDecoder().decode(Challenge81.ORIGINAL);
    byte[] flipped = Base64.getDecoder().decode(FLIPPED);

    assertThat(original).hasSize(Challenge81.IV_LENGTH * 3);
    assertThat(flipped).hasSize(original.length);
    for (int i = 0; i < original.length; i++) {
      int expected = original[i];
      if (i == Challenge81.LAST_LETTER_INDEX) {
        expected ^= 'A' ^ 'E';
      }
      assertThat(flipped[i]).isEqualTo((byte) expected);
    }

    var source =
        Files.readString(
            Path.of("src/main/java/org/owasp/wrongsecrets/challenges/docker/Challenge81.java"));
    assertThat(source).doesNotContain("SecretKeySpec").doesNotContain("AES/CBC");
  }

  @Test
  void challenge81ShouldBeRegisteredAndSolveable() {
    var definition = challenges.findByShortName("challenge-81");

    assertThat(definition).isPresent();
    var challenge = challenges.getChallenge(definition.get()).getFirst();

    assertThat(challenge).isInstanceOf(Challenge81.class);
    assertThat(challenge.answerCorrect(FLIPPED)).isTrue();
  }
}
