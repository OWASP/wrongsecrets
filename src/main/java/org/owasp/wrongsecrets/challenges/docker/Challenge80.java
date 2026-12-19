package org.owasp.wrongsecrets.challenges.docker;

import static org.owasp.wrongsecrets.Challenges.ErrorResponses.DECRYPTION_ERROR;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import lombok.extern.slf4j.Slf4j;
import org.owasp.wrongsecrets.challenges.FixedAnswerChallenge;
import org.springframework.stereotype.Component;

/**
 * Two AES-GCM messages encrypted under one key and one 12-byte IV. The key is not in the
 * repository. The first plaintext is public, so the second falls out of the ciphertext XOR.
 */
@Slf4j
@Component
public class Challenge80 extends FixedAnswerChallenge {

  static final int NONCE_LENGTH = 12;
  static final int TAG_LENGTH = 16;

  static final String KNOWN_PLAINTEXT = "This plaintext is not secret!";

  /** Base64 of nonce || ciphertext || tag. The nonce is the same as {@link #MESSAGE_B}. */
  static final String MESSAGE_A =
      "AAAAAAAAAAAAAAABO6QEsDYxOTM/P3WvXfOWmwrtTj8AOm7qlnge+Ja03VceRDd1rQYIaFjMkyS9";

  /** Base64 of nonce || ciphertext || tag. */
  static final String MESSAGE_B =
      "AAAAAAAAAAAAAAABHakYsHMleDw5P2KvCOvTkxK+DSQcfzD8kGkJ6cNC+oYy0VkVftw+0L2CDGS5";

  @Override
  public String getAnswer() {
    try {
      byte[] known = KNOWN_PLAINTEXT.getBytes(StandardCharsets.UTF_8);
      byte[] ciphertextA = ciphertext(MESSAGE_A, known.length);
      byte[] ciphertextB = ciphertext(MESSAGE_B, known.length);
      byte[] secret = new byte[known.length];
      for (int i = 0; i < known.length; i++) {
        secret[i] = (byte) (known[i] ^ ciphertextA[i] ^ ciphertextB[i]);
      }
      return new String(secret, StandardCharsets.UTF_8);
    } catch (IllegalArgumentException e) {
      log.warn("Could not recover the secret of challenge 80", e);
      return DECRYPTION_ERROR;
    }
  }

  private static byte[] ciphertext(String message, int plaintextLength) {
    byte[] raw = Base64.getDecoder().decode(message);
    int ciphertextStart = NONCE_LENGTH;
    int ciphertextEnd = raw.length - TAG_LENGTH;
    if (ciphertextEnd - ciphertextStart != plaintextLength) {
      throw new IllegalArgumentException("Ciphertext length does not match the known plaintext");
    }
    byte[] ciphertext = new byte[plaintextLength];
    System.arraycopy(raw, ciphertextStart, ciphertext, 0, plaintextLength);
    return ciphertext;
  }
}
