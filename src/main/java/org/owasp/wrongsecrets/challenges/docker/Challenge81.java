package org.owasp.wrongsecrets.challenges.docker;

import static org.owasp.wrongsecrets.Challenges.ErrorResponses.DECRYPTION_ERROR;

import java.util.Base64;
import lombok.extern.slf4j.Slf4j;
import org.owasp.wrongsecrets.challenges.FixedAnswerChallenge;
import org.springframework.stereotype.Component;

/**
 * AES-CBC ciphertext with no HMAC. The plaintext is one block ending in {@code A}. Flipping the
 * matching IV byte changes that letter to {@code E} and leaves the padding block valid.
 */
@Slf4j
@Component
public class Challenge81 extends FixedAnswerChallenge {

  static final int IV_LENGTH = 16;

  /** Index of the IV byte that is XORed into the last plaintext byte. */
  static final int LAST_LETTER_INDEX = 15;

  /** Base64 of IV || ciphertext || padding block. The plaintext is {@code ENDS-WITH-CHAR-A}. */
  static final String ORIGINAL =
      "Dx4tPEtaaXiHlqW0w9Lh8Fy7UDhc6dYhsCutwGoMZna0MgUJ9x9JnvPqpAU7rUnj";

  @Override
  public String getAnswer() {
    try {
      byte[] blob = Base64.getDecoder().decode(ORIGINAL);
      if (blob.length <= LAST_LETTER_INDEX) {
        throw new IllegalArgumentException("Ciphertext is shorter than the IV");
      }
      blob[LAST_LETTER_INDEX] ^= 'A' ^ 'E';
      return Base64.getEncoder().encodeToString(blob);
    } catch (IllegalArgumentException e) {
      log.warn("Could not build the modified ciphertext of challenge 81", e);
      return DECRYPTION_ERROR;
    }
  }
}
