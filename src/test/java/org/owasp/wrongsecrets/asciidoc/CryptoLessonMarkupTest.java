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
  void challengeTemplateShouldMountTheBrowserLesson() throws Exception {
    var template = Files.readString(Path.of("src/main/resources/templates/challenge.html"));

    assertThat(template).contains("class=\"crypto-lesson\"");
    assertThat(template).contains("th:src=\"@{/crypto-lessons.js}\"");
    assertThat(template).contains("challenge.link == 'challenge-80'");
    assertThat(template).contains("challenge.link == 'challenge-81'");
    assertThat(template).contains("challenge.link == 'challenge-82'");
  }
}
