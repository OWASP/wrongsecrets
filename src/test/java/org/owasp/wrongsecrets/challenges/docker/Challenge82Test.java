package org.owasp.wrongsecrets.challenges.docker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.owasp.wrongsecrets.Challenges;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class Challenge82Test {

  private static final String EXPECTED_SECRET = "padding-oracle-secret";

  @Autowired private Challenges challenges;
  @Autowired private MockMvc mvc;

  @Test
  void spoilerShouldBeThePlaintextBehindTheOracle() {
    var challenge = new Challenge82();

    assertThat(challenge.spoiler().solution()).isEqualTo(EXPECTED_SECRET);
    assertThat(challenge.answerCorrect(EXPECTED_SECRET)).isTrue();
  }

  @Test
  void incorrectAnswersShouldNotSolveChallenge() {
    var challenge = new Challenge82();

    assertThat(challenge.answerCorrect("wrong answer")).isFalse();
    assertThat(challenge.answerCorrect("")).isFalse();
    assertThat(challenge.answerCorrect(Challenge82.CIPHERTEXT)).isFalse();
    assertThat(challenge.answerCorrect(Challenge82.OK)).isFalse();
  }

  @Test
  void oracleShouldAcceptTheRealCiphertextAndRejectABrokenOne() {
    assertThat(Challenge82.judge(Challenge82.CIPHERTEXT)).isEqualTo(Challenge82.OK);

    byte[] blob = Base64.getDecoder().decode(Challenge82.CIPHERTEXT);
    blob[blob.length - 1] ^= 0x01;
    String broken = Base64.getEncoder().encodeToString(blob);

    assertThat(Challenge82.judge(broken)).isEqualTo(Challenge82.BAD_PADDING);
    assertThat(Challenge82.judge(null)).isEqualTo(Challenge82.BAD_PADDING);
    assertThat(Challenge82.judge("not base64 !!!")).isEqualTo(Challenge82.BAD_PADDING);
  }

  @Test
  void oracleShouldRevealThePlaintextOneByteAtATime() {
    byte[] blob = Base64.getDecoder().decode(Challenge82.CIPHERTEXT);
    byte[][] blocks = new byte[blob.length / 16][16];
    for (int i = 0; i < blocks.length; i++) {
      System.arraycopy(blob, i * 16, blocks[i], 0, 16);
    }

    byte[] recovered = new byte[(blocks.length - 1) * 16];
    for (int block = 0; block < blocks.length - 1; block++) {
      byte[] plain = decryptBlock(blocks[block], blocks[block + 1]);
      System.arraycopy(plain, 0, recovered, block * 16, 16);
    }
    int pad = recovered[recovered.length - 1] & 0xff;
    String secret = new String(recovered, 0, recovered.length - pad);

    assertThat(secret).isEqualTo(EXPECTED_SECRET);
  }

  @Test
  void oracleEndpointShouldAnswerOkOrBadPadding() throws Exception {
    mvc.perform(get("/challenge/82/oracle").param("ciphertext", Challenge82.CIPHERTEXT))
        .andExpect(status().isOk())
        .andExpect(content().string(Challenge82.OK));

    mvc.perform(get("/challenge/82/oracle").param("ciphertext", "AAAA"))
        .andExpect(status().isOk())
        .andExpect(content().string(Challenge82.BAD_PADDING));
  }

  @Test
  void explanationShouldNotContainTheKey() throws Exception {
    var explanation = Files.readString(Path.of("src/main/resources/explanations/challenge82.adoc"));
    var hint = Files.readString(Path.of("src/main/resources/explanations/challenge82_hint.adoc"));

    assertThat(explanation).doesNotContain(EXPECTED_SECRET).contains("/challenge/82/oracle");
    assertThat(hint).doesNotContain(EXPECTED_SECRET);
  }

  @Test
  void challenge82ShouldBeRegisteredAndSolveable() {
    var definition = challenges.findByShortName("challenge-82");

    assertThat(definition).isPresent();
    var challenge = challenges.getChallenge(definition.get()).getFirst();

    assertThat(challenge).isInstanceOf(Challenge82.class);
    assertThat(challenge.answerCorrect(EXPECTED_SECRET)).isTrue();
  }

  private static byte[] decryptBlock(byte[] previous, byte[] block) {
    byte[] intermediate = new byte[16];
    byte[] plain = new byte[16];
    for (int index = 15; index >= 0; index--) {
      int padding = 16 - index;
      byte[] crafted = new byte[16];
      for (int later = index + 1; later < 16; later++) {
        crafted[later] = (byte) (intermediate[later] ^ padding);
      }
      int found = -1;
      for (int guess = 0; guess < 256; guess++) {
        crafted[index] = (byte) guess;
        if (!Challenge82.OK.equals(Challenge82.judge(encode(crafted, block)))) {
          continue;
        }
        if (index == 15) {
          byte[] check = crafted.clone();
          check[14] ^= 1;
          if (!Challenge82.OK.equals(Challenge82.judge(encode(check, block)))) {
            continue;
          }
        }
        found = guess;
        break;
      }
      if (found < 0) {
        throw new AssertionError("oracle did not accept a padding byte at " + index);
      }
      intermediate[index] = (byte) (found ^ padding);
      plain[index] = (byte) (intermediate[index] ^ previous[index]);
    }
    return plain;
  }

  private static String encode(byte[] previous, byte[] block) {
    byte[] blob = new byte[previous.length + block.length];
    System.arraycopy(previous, 0, blob, 0, previous.length);
    System.arraycopy(block, 0, blob, previous.length, block.length);
    return Base64.getEncoder().encodeToString(blob);
  }
}
