package org.owasp.wrongsecrets.challenges.docker;

import static org.owasp.wrongsecrets.Challenges.ErrorResponses.DECRYPTION_ERROR;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;
import org.owasp.wrongsecrets.challenges.FixedAnswerChallenge;
import org.springframework.stereotype.Component;

/**
 * AES-CBC ciphertext whose only public signal is whether PKCS#7 padding is valid. The plaintext is
 * recovered by asking that oracle, not by reading a key off this page.
 */
@Slf4j
@Component
@SuppressFBWarnings(
    value = {"CIPHER_INTEGRITY", "HARD_CODE_KEY", "STATIC_IV"},
    justification = "Challenge 82 uses a fixed key and a supplied IV for a CBC padding oracle")
public class Challenge82 extends FixedAnswerChallenge {

  static final String BAD_PADDING = "bad padding";
  static final String OK = "ok";

  /** Base64 of IV || ciphertext. The plaintext is recovered through {@link #judge}. */
  static final String CIPHERTEXT =
      "Dx4tPEtaaXiHlqW0w9Lh8EMwErbrq+Ky+4I3a7TPw7aRfrvg9ZwQuLtpB+ZcMpdX";

  private static final byte[] KEY =
      new byte[] {
        0x00,
        0x11,
        0x22,
        0x33,
        0x44,
        0x55,
        0x66,
        0x77,
        (byte) 0x88,
        (byte) 0x99,
        (byte) 0xaa,
        (byte) 0xbb,
        (byte) 0xcc,
        (byte) 0xdd,
        (byte) 0xee,
        (byte) 0xff
      };

  /**
   * Reports whether {@code ciphertext} decrypts to valid PKCS#7 padding. The body is {@code ok} or
   * {@code bad padding}, never the plaintext.
   */
  static String judge(String ciphertext) {
    if (ciphertext == null || ciphertext.isBlank()) {
      return BAD_PADDING;
    }
    try {
      byte[] blob = Base64.getDecoder().decode(ciphertext.replace(' ', '+'));
      return paddingValid(blob) ? OK : BAD_PADDING;
    } catch (IllegalArgumentException | GeneralSecurityException e) {
      return BAD_PADDING;
    }
  }

  @Override
  public String getAnswer() {
    try {
      byte[] raw = decrypt(Base64.getDecoder().decode(CIPHERTEXT));
      int pad = raw[raw.length - 1] & 0xff;
      return new String(raw, 0, raw.length - pad, StandardCharsets.UTF_8);
    } catch (GeneralSecurityException | IllegalArgumentException e) {
      log.warn("Could not decrypt the secret of challenge 82", e);
      return DECRYPTION_ERROR;
    }
  }

  private static boolean paddingValid(byte[] blob) throws GeneralSecurityException {
    if (blob.length < 32 || blob.length % 16 != 0) {
      return false;
    }
    byte[] raw = decrypt(blob);
    int pad = raw[raw.length - 1] & 0xff;
    if (pad < 1 || pad > 16) {
      return false;
    }
    for (int i = raw.length - pad; i < raw.length; i++) {
      if ((raw[i] & 0xff) != pad) {
        return false;
      }
    }
    return true;
  }

  private static byte[] decrypt(byte[] blob) throws GeneralSecurityException {
    Cipher cipher = Cipher.getInstance("AES/CBC/NoPadding");
    cipher.init(
        Cipher.DECRYPT_MODE, new SecretKeySpec(KEY, "AES"), new IvParameterSpec(blob, 0, 16));
    return cipher.doFinal(blob, 16, blob.length - 16);
  }
}
