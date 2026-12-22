package org.owasp.wrongsecrets.asciidoc;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class CryptoLessonMarkupTest {

  @Test
  void challengePagesShouldExposeFoldableSourceBlocks() throws Exception {
    var generator = new AsciiDocGenerator();
    for (int number : new int[] {80, 81, 82}) {
      String explanation = generator.generate("explanations/challenge" + number);
      String hint = generator.generate("explanations/challenge" + number + "_hint");

      assertThat(explanation).contains("listingblock").contains("language-python");
      assertThat(hint).contains("listingblock").contains("language-python");
    }
  }

  @Test
  void snippetFilesShouldExistWithCryptoLessonMarkup() throws Exception {
    for (int number : new int[] {80, 81, 82}) {
      var snippet =
          Files.readString(
              Path.of(
                  "src/main/resources/challenges/challenge-"
                      + number
                      + "/challenge-"
                      + number
                      + ".snippet"));

      assertThat(snippet).contains("class=\"crypto-lesson\"");
      assertThat(snippet).contains("data-lesson=${challenge.link}");
      assertThat(snippet).contains("<script>");
    }
  }

  @Test
  void yamlShouldConfigureUiSnippetsForChallenges80To82() throws Exception {
    var yaml =
        Files.readString(Path.of("src/main/resources/wrong-secrets-configuration.yaml"));

    for (int number : new int[] {80, 81, 82}) {
      assertThat(yaml)
          .contains(
              "ui-snippet: \"challenges/challenge-"
                  + number
                  + "/challenge-"
                  + number
                  + ".snippet\"");
    }
  }
}
