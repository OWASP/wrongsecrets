package org.owasp.wrongsecrets.challenges.docker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.owasp.wrongsecrets.Challenges.ErrorResponses.DECRYPTION_ERROR;
import static org.owasp.wrongsecrets.Challenges.ErrorResponses.FILE_MOUNT_ERROR;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Base64;
import java.util.HashSet;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class Challenge83Test {

  private static final String DATABASE_LOCATION =
      "challenges/challenge-83/wrongsecrets-users.sqlite";

  @Test
  void spoilerShouldGiveThePasswordOfTheSelectedTargetUser() {
    var challenge = new Challenge83(new ClassPathResource(DATABASE_LOCATION));

    assertThat(challenge.spoiler().solution())
        .isNotEmpty()
        .isNotEqualTo(DECRYPTION_ERROR)
        .isNotEqualTo(FILE_MOUNT_ERROR);
    assertThat(challenge.answerCorrect(challenge.spoiler().solution())).isTrue();
    assertThat(challenge.answerCorrect("not-the-password-of-the-target-user")).isFalse();
  }

  @Test
  void displayedUsernameAndAnswerShouldStayConsistent() {
    var challenge = new Challenge83(new ClassPathResource(DATABASE_LOCATION));

    var targetUsername = challenge.getTargetUsername();

    assertThat(targetUsername).isNotBlank();
    assertThat(challenge.getTargetUsername()).isEqualTo(targetUsername);
    assertThat(challenge.getAnswer()).isEqualTo(challenge.spoiler().solution());
  }

  @Test
  void targetUsernameShouldExistInTheShippedDatabase() throws Exception {
    var challenge = new Challenge83(new ClassPathResource(DATABASE_LOCATION));
    var targetUsername = challenge.getTargetUsername();

    try (var connection = DriverManager.getConnection(databaseUrl());
        var statement =
            connection.prepareStatement("SELECT COUNT(*) FROM users WHERE username = ?")) {
      statement.setString(1, targetUsername);
      try (var resultSet = statement.executeQuery()) {
        assertThat(resultSet.next()).isTrue();
        assertThat(resultSet.getInt(1)).isEqualTo(1);
      }
    }
  }

  @Test
  void everyUserInTheShippedDatabaseShouldBeDecryptableOffline() throws Exception {
    var userCount = 0;
    var distinctCiphertexts = new HashSet<String>();

    try (var connection = DriverManager.getConnection(databaseUrl());
        var statement = connection.createStatement();
        var resultSet =
            statement.executeQuery(
                "SELECT username, cipher_algorithm, password_encrypted FROM users")) {
      while (resultSet.next()) {
        var cipherText = resultSet.getString("password_encrypted");
        var password = decrypt(cipherText);

        assertThat(resultSet.getString("username")).isNotBlank();
        assertThat(resultSet.getString("cipher_algorithm")).isEqualTo("aes-128-ecb");
        assertThat(password).isNotBlank();
        distinctCiphertexts.add(cipherText);
        userCount++;
      }
    }

    assertThat(userCount).isBetween(1900, 2100);
    assertThat(distinctCiphertexts.size()).isLessThan(userCount);
  }

  @Test
  void shouldReportAnErrorWhenTheDatabaseIsMissing() {
    var challenge =
        new Challenge83(new ClassPathResource("challenges/challenge-83/does-not-exist.sqlite"));

    assertThat(challenge.spoiler().solution()).isEqualTo(FILE_MOUNT_ERROR);
    assertThat(challenge.answerCorrect(FILE_MOUNT_ERROR)).isTrue();
  }

  private String databaseUrl() throws Exception {
    var databasePath = Path.of(new ClassPathResource(DATABASE_LOCATION).getURL().toURI());
    return "jdbc:sqlite:" + databasePath;
  }

  private String decrypt(String cipherText) throws Exception {
    var cipher = Cipher.getInstance("AES");
    cipher.init(
        Cipher.DECRYPT_MODE,
        new SecretKeySpec(Challenge83.ENCRYPTION_KEY.getBytes(StandardCharsets.UTF_8), "AES"));
    return new String(
        cipher.doFinal(Base64.getDecoder().decode(cipherText)), StandardCharsets.UTF_8);
  }
}
