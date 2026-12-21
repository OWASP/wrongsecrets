package org.owasp.wrongsecrets.challenges.docker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.owasp.wrongsecrets.Challenges.ErrorResponses.FILE_MOUNT_ERROR;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.bcrypt.BCrypt;

class Challenge77Test {

  private static final String DATABASE_LOCATION =
      "challenges/challenge-77/wrongsecrets-users.sqlite";

  @Test
  void spoilerShouldGiveThePasswordOfTheSelectedTargetUser() {
    var challenge = new Challenge77(new ClassPathResource(DATABASE_LOCATION));

    assertThat(challenge.spoiler().solution()).isNotEmpty().isNotEqualTo(FILE_MOUNT_ERROR);
    assertThat(challenge.answerCorrect(challenge.spoiler().solution())).isTrue();
    assertThat(challenge.answerCorrect("not-the-password-of-the-target-user")).isFalse();
  }

  @Test
  void displayedUsernameAndAnswerShouldStayConsistent() {
    var challenge = new Challenge77(new ClassPathResource(DATABASE_LOCATION));

    var targetUsername = challenge.getTargetUsername();

    assertThat(targetUsername).isNotBlank();
    assertThat(challenge.getTargetUsername()).isEqualTo(targetUsername);
    assertThat(challenge.getAnswer()).isEqualTo(challenge.spoiler().solution());
  }

  @Test
  void targetUsernameAndAnswerShouldMatchStoredBcryptHash() throws Exception {
    var challenge = new Challenge77(new ClassPathResource(DATABASE_LOCATION));
    var targetUsername = challenge.getTargetUsername();
    var targetPassword = challenge.spoiler().solution();

    try (var connection = DriverManager.getConnection(databaseUrl());
        var statement =
            connection.prepareStatement("SELECT password_hash FROM users WHERE username = ?")) {
      statement.setString(1, targetUsername);
      try (var resultSet = statement.executeQuery()) {
        assertThat(resultSet.next()).isTrue();
        var storedHash = resultSet.getString("password_hash");
        assertThat(BCrypt.checkpw(targetPassword, storedHash)).isTrue();
      }
    }
  }

  @Test
  void shippedDatabaseShouldContainUniquelySaltedCrackableBcryptHashes() throws Exception {
    var userCount = 0;
    var distinctHashes = new HashSet<String>();

    try (var connection = DriverManager.getConnection(databaseUrl());
        var statement = connection.createStatement();
        var resultSet =
            statement.executeQuery("SELECT username, hash_algorithm, password_hash FROM users")) {
      while (resultSet.next()) {
        var username = resultSet.getString("username");
        var algorithm = resultSet.getString("hash_algorithm");
        var hash = resultSet.getString("password_hash");

        assertThat(username).isNotBlank();
        assertThat(algorithm).isEqualTo("bcrypt");
        assertThat(hash).startsWith("$2a$04$");
        distinctHashes.add(hash);
        if (userCount < 25) {
          assertThat(Challenge77.recoverPasswordFromHash(hash)).isNotNull();
        }
        userCount++;
      }
    }

    assertThat(userCount).isBetween(1900, 2100);
    assertThat(distinctHashes).hasSize(userCount);
  }

  @Test
  void shouldReportAnErrorWhenTheDatabaseIsMissing() {
    var challenge =
        new Challenge77(new ClassPathResource("challenges/challenge-77/does-not-exist.sqlite"));

    assertThat(challenge.spoiler().solution()).isEqualTo(FILE_MOUNT_ERROR);
    assertThat(challenge.answerCorrect(FILE_MOUNT_ERROR)).isTrue();
  }

  private String databaseUrl() throws Exception {
    var databasePath = Path.of(new ClassPathResource(DATABASE_LOCATION).getURL().toURI());
    return "jdbc:sqlite:" + databasePath;
  }
}
