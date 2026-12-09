package org.owasp.wrongsecrets.challenges;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.owasp.wrongsecrets.definitions.ChallengeCategory;
import org.owasp.wrongsecrets.definitions.ChallengeDefinition;
import org.owasp.wrongsecrets.definitions.ChallengeName;
import org.owasp.wrongsecrets.definitions.Ctf;
import org.owasp.wrongsecrets.definitions.Difficulty;
import org.owasp.wrongsecrets.definitions.Navigator;
import org.owasp.wrongsecrets.definitions.TaskBox;

class ChallengeUITaskBoxTest {

  @Test
  void configuredBoxReplacesTheCategoryGuess() {
    ChallengeUI ui =
        ui(
            new TaskBox(
                null, "this application", "/rag/search", "indexed text chunks from the search"),
            true);

    assertThat(ui.isTaskBoxVisible()).isTrue();
    assertThat(ui.getTaskWhere()).isEqualTo("this application");
    assertThat(ui.getTaskWhereHref()).isEqualTo("/rag/search");
    assertThat(ui.isTaskWhereExternal()).isFalse();
    assertThat(ui.getLookForHint()).isEqualTo("indexed text chunks from the search");
  }

  @Test
  void globalFlagAndPerChallengeFlagHideTheBox() {
    TaskBox box = new TaskBox(null, "this application", "/rag/search", "chunks");

    assertThat(ui(box, false).isTaskBoxVisible()).isFalse();
    assertThat(
            ui(new TaskBox(false, "this application", "/rag/search", "chunks"), true)
                .isTaskBoxVisible())
        .isFalse();
  }

  @Test
  void missingBoxFallsBackToTheRepositoryAndCategory() {
    ChallengeUI ui = ui(null, true);

    assertThat(ui.isTaskBoxVisible()).isTrue();
    assertThat(ui.getTaskWhere()).isEqualTo("the WrongSecrets repository");
    assertThat(ui.getTaskWhereHref()).isEqualTo("https://github.com/OWASP/wrongsecrets");
    assertThat(ui.isTaskWhereExternal()).isTrue();
    assertThat(ui.getLookForHint()).contains("AI prompts");
  }

  @Test
  void unsafeWhereLinksAreDropped() {
    assertThat(
            ui(new TaskBox(true, "here", "javascript:alert(1)", "chunks"), true).getTaskWhereHref())
        .isNull();
    assertThat(
            ui(new TaskBox(true, "here", "http://example.com", "chunks"), true).getTaskWhereHref())
        .isNull();
    assertThat(ui(new TaskBox(true, "here", "//example.com", "chunks"), true).getTaskWhereHref())
        .isNull();
  }

  private static ChallengeUI ui(TaskBox box, boolean globallyEnabled) {
    Difficulty difficulty = new Difficulty("easy");
    ChallengeDefinition definition =
        new ChallengeDefinition(
            new ChallengeName("Challenge 76", "challenge-76"),
            List.of(),
            difficulty,
            new ChallengeCategory("AI"),
            new Ctf(true),
            null,
            null,
            box);
    return ChallengeUI.toUI(
        definition,
        null,
        null,
        List.of(difficulty),
        List.of(),
        new Navigator(List.of(definition), definition),
        globallyEnabled);
  }
}
