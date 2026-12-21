package org.owasp.wrongsecrets.asciidoc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CryptoLessonPageTest {

  @Autowired private MockMvc mvc;

  @Test
  void cryptoLessonsShouldMountOnlyOnChallenges80To82() throws Exception {
    for (int number : new int[] {80, 81, 82}) {
      String html = page("/challenge/challenge-" + number);

      assertThat(html).contains("data-lesson=\"challenge-" + number + "\"");
      assertThat(html).contains("src=\"/crypto-lessons.js\"");
      assertThat(html).contains("listingblock").contains("language-python");
    }

    assertThat(page("/challenge/challenge-79")).doesNotContain("crypto-lessons.js");
  }

  private String page(String path) throws Exception {
    return mvc.perform(get(path))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();
  }
}
