package org.owasp.wrongsecrets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.owasp.wrongsecrets.challenges.Spoiler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
    properties = {"K8S_ENV=DOCKER"},
    classes = WrongSecretsApplication.class)
@AutoConfigureMockMvc
class ChallengesControllerTest {

  @Autowired private MockMvc mvc;

  @Test
  void startingChallengeShouldClearCorrectOrIncorrectMessage() throws Exception {
    this.mvc
        .perform(
            post("/challenge/challenge-0")
                .param("solution", "wrong")
                .param("action", "submit")
                .with(csrf()))
        .andExpect(status().isOk())
        .andExpect(model().attributeDoesNotExist("answerCorrect"))
        .andExpect(model().attributeExists("answerIncorrect"));
  }

  @Test
  void shouldReturnSpoiler() throws Exception {
    this.mvc
        .perform(get("/spoil/challenge-0"))
        .andExpect(status().isOk())
        .andExpect(model().attribute("spoiler", new Spoiler("The first answer")));
  }

  @Test
  void shouldReturnNotFound() throws Exception {
    this.mvc.perform(get("/challenge/-1")).andExpect(status().isNotFound());
    this.mvc.perform(get("/challenge/99999999")).andExpect(status().isNotFound());
  }

  @Test
  void challengePageLeadsWithTheLessonInsteadOfRepeatedChrome() throws Exception {
    String first = page("/challenge/challenge-0");
    String last = page("/challenge/challenge-76");

    assertThat(first).doesNotContain("Welcome to challenge");
    assertThat(first).contains("data-cy=\"task-box\"");
    assertThat(first).contains("Your Task");
    assertThat(first).contains("the sample answer written in the opening instructions");
    assertThat(first).doesNotContain("You have finished all the doable challenges");
    assertThat(first).containsOnlyOnce("data-cy=\"submit-textbox-btn\"");
    assertThat(first).containsOnlyOnce("data-cy=\"clear-textbox-btn\"");
    assertThat(first).contains("href=\"/challenge/challenge-1\"");

    assertThat(last).contains("The secret in the vector store");
    assertThat(last).contains("indexed text chunks from the search");
    assertThat(last).contains("href=\"/rag/search\"");
    assertThat(last).doesNotContain("AI prompts, model configurations, or chat history.");
    assertThat(last).contains("href=\"/rag/search?q=credential\"");
    assertThat(last).contains("What happens if you search with no query?");
    assertThat(last).contains("href=\"/challenge/challenge-75\"");
    assertThat(last).doesNotContain("href=\"/challenge/challenge-77\"");
    assertThat(last).contains("are fictional");
    assertThat(last).doesNotContain("You have finished all the doable challenges");
  }

  private String page(String path) throws Exception {
    return this.mvc
        .perform(get(path))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString(StandardCharsets.UTF_8);
  }
}
