package org.owasp.wrongsecrets.challenges.docker;

import static org.owasp.wrongsecrets.Challenges.ErrorResponses.FILE_MOUNT_ERROR;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HexFormat;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.owasp.wrongsecrets.challenges.FixedAnswerChallenge;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/**
 * Challenge about intentionally vulnerable password hashing in a shipped SQLite user database. The
 * database holds 2000 synthetic user records whose passwords are stored as unsalted MD5 hashes. At
 * runtime one database user is selected as the target: its username is displayed in the explanation
 * and the cracked plaintext password of that exact user is the answer of this challenge.
 */
@Slf4j
@Component
public class Challenge77 extends FixedAnswerChallenge {

  static final List<String> BASE_WORDS =
      List.of(
          "password",
          "welcome",
          "sunshine",
          "princess",
          "football",
          "baseball",
          "dragon",
          "monkey",
          "shadow",
          "master",
          "summer",
          "winter",
          "coffee",
          "cookie",
          "flower",
          "garden",
          "orange",
          "purple",
          "silver",
          "golden",
          "secret",
          "qwerty",
          "cheese",
          "rocket",
          "planet");

  private static final String TARGET_USER_QUERY =
      "SELECT username, password_hash FROM users ORDER BY RANDOM() LIMIT 1";

  private final Resource databaseFile;

  private volatile DatabaseUser targetUser;

  /**
   * Constructor for creating a new Challenge77 object.
   *
   * @param databaseFile the SQLite database containing the synthetic user records.
   */
  public Challenge77(
      @Value("classpath:challenges/challenge-77/wrongsecrets-users.sqlite") Resource databaseFile) {
    this.databaseFile = databaseFile;
  }

  /**
   * Gives the username of the user that is dynamically selected as the target of this challenge,
   * this is the username that gets displayed in the explanation.
   *
   * @return the username of the selected target user.
   */
  public String getTargetUsername() {
    return targetUser().username();
  }

  @Override
  public String getAnswer() {
    return targetUser().password();
  }

  private DatabaseUser targetUser() {
    DatabaseUser user = targetUser;
    if (user == null) {
      synchronized (this) {
        if (targetUser == null) {
          targetUser = loadTargetUser();
        }
        user = targetUser;
      }
    }
    return user;
  }

  private DatabaseUser loadTargetUser() {
    Path temporaryDatabase = null;
    try {
      temporaryDatabase = Files.createTempFile("wrongsecrets-challenge77", ".sqlite");
      try (var inputStream = databaseFile.getInputStream()) {
        Files.copy(inputStream, temporaryDatabase, StandardCopyOption.REPLACE_EXISTING);
      }
      try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + temporaryDatabase);
          var statement = connection.createStatement();
          var resultSet = statement.executeQuery(TARGET_USER_QUERY)) {
        if (resultSet.next()) {
          String username = resultSet.getString("username");
          String passwordHash = resultSet.getString("password_hash");
          String recoveredPassword = recoverPasswordFromHash(passwordHash);
          if (recoveredPassword != null) {
            return new DatabaseUser(username, recoveredPassword);
          }
          log.warn("Could not crack the MD5 hash of the target user of challenge 77");
        } else {
          log.warn("No users found in the user database of challenge 77");
        }
      }
    } catch (IOException | SQLException e) {
      log.warn("Could not read the user database of challenge 77", e);
    } catch (NoSuchAlgorithmException e) {
      log.warn("Could not initialize MD5 digest for challenge 77", e);
    } finally {
      deleteTemporaryDatabase(temporaryDatabase);
    }
    return DatabaseUser.error(FILE_MOUNT_ERROR);
  }

  @SuppressFBWarnings(
      value = "WEAK_MESSAGE_DIGEST_MD5",
      justification = "Intentionally weak unsalted MD5 for educational password-cracking challenge")
  static String recoverPasswordFromHash(String expectedHash) throws NoSuchAlgorithmException {
    // codeql[java/weak-cryptographic-algorithm] Intentionally weak unsalted MD5 for educational
    // challenge about vulnerable password storage
    MessageDigest md5 = MessageDigest.getInstance("MD5");
    HexFormat hex = HexFormat.of();
    for (String word : BASE_WORDS) {
      for (int suffix = 0; suffix < 100; suffix++) {
        String candidate = String.format("%s%02d", word, suffix);
        String candidateHash =
            hex.formatHex(md5.digest(candidate.getBytes(StandardCharsets.UTF_8)));
        if (candidateHash.equalsIgnoreCase(expectedHash)) {
          return candidate;
        }
      }
    }
    return null;
  }

  private void deleteTemporaryDatabase(Path temporaryDatabase) {
    if (temporaryDatabase == null) {
      return;
    }
    try {
      Files.deleteIfExists(temporaryDatabase);
    } catch (IOException e) {
      log.debug("Could not delete the temporary database copy of challenge 77", e);
    }
  }

  private record DatabaseUser(String username, String password) {

    private static DatabaseUser error(String password) {
      return new DatabaseUser("unknown", password);
    }
  }
}
