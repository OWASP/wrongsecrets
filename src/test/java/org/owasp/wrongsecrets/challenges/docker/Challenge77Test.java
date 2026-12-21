package org.owasp.wrongsecrets.challenges.docker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.owasp.wrongsecrets.Challenges.ErrorResponses.FILE_MOUNT_ERROR;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.DriverManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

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
  void targetUsernameShouldExistInTheShippedDatabase() throws Exception {
    var challenge = new Challenge77(new ClassPathResource(DATABASE_LOCATION));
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
  void everyUserInTheShippedDatabaseShouldHaveCrackableUnsaltedMd5Hash() throws Exception {
    var lookup = new HashMap<String, String>();
    var md5 = MessageDigest.getInstance("MD5");
    var hex = HexFormat.of();
    for (String word : Challenge77.BASE_WORDS) {
      for (int suffix = 0; suffix < 100; suffix++) {
        String candidate = String.format("%s%02d", word, suffix);
        lookup.put(
            hex.formatHex(md5.digest(candidate.getBytes(StandardCharsets.UTF_8))), candidate);
      }
    }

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
        assertThat(algorithm).isEqualTo("md5");
        assertThat(lookup).containsKey(hash);
        distinctHashes.add(hash);
        userCount++;
      }
    }

    assertThat(userCount).isBetween(1900, 2100);
    assertThat(distinctHashes.size()).isLessThan(userCount);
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
