package org.owasp.wrongsecrets.challenges.docker;

import static org.owasp.wrongsecrets.Challenges.ErrorResponses.FILE_MOUNT_ERROR;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.owasp.wrongsecrets.challenges.FixedAnswerChallenge;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.stereotype.Component;

/**
 * Challenge demonstrating that even properly salted bcrypt password hashes are vulnerable once an
 * attacker gains access to the database if users choose weak passwords. The shipped SQLite database
 * holds 2000 synthetic user records whose weak passwords are stored as uniquely salted bcrypt
 * hashes. At runtime one database user is selected as the target: its username is displayed in the
 * explanation and the cracked plaintext password of that exact user is the answer of this
 * challenge.
 */
@Slf4j
@Component
public class Challenge77 extends FixedAnswerChallenge {

  static final List<String> COMMON_PASSWORDS =
      List.of(
          "123456",
          "password",
          "12345678",
          "qwerty",
          "123456789",
          "12345",
          "1234",
          "111111",
          "1234567",
          "dragon",
          "123123",
          "baseball",
          "abc123",
          "football",
          "monkey",
          "letmein",
          "shadow",
          "master",
          "666666",
          "qwertyuiop",
          "123321",
          "mustang",
          "1234567890",
          "michael",
          "654321",
          "superman",
          "1qaz2wsx",
          "7777777",
          "121212",
          "000000",
          "qazwsx",
          "123qwe",
          "trustno1",
          "jordan",
          "jennifer",
          "zxcvbnm",
          "asdfgh",
          "hunter",
          "buster",
          "soccer",
          "harley",
          "batman",
          "andrew",
          "tigger",
          "sunshine",
          "iloveyou",
          "2000",
          "charlie",
          "robert",
          "thomas",
          "hockey",
          "ranger",
          "daniel",
          "starwars",
          "112233",
          "george",
          "computer",
          "michelle",
          "jessica",
          "pepper",
          "1111",
          "zxcvbn",
          "555555",
          "11111111",
          "131313",
          "freedom",
          "777777",
          "pass",
          "maggie",
          "159753",
          "aaaaaa",
          "ginger",
          "princess",
          "joshua",
          "cheese",
          "amanda",
          "summer",
          "love",
          "ashley",
          "nicole",
          "chelsea",
          "matthew",
          "access",
          "yankees",
          "987654321",
          "dallas",
          "austin",
          "thunder",
          "taylor",
          "matrix",
          "welcome",
          "admin",
          "password1",
          "qwerty123",
          "coffee",
          "cookie",
          "flower",
          "garden",
          "silver",
          "secret");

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
          log.warn("Could not crack the bcrypt hash of the target user of challenge 77");
        } else {
          log.warn("No users found in the user database of challenge 77");
        }
      }
    } catch (IOException | SQLException e) {
      log.warn("Could not read the user database of challenge 77", e);
    } finally {
      deleteTemporaryDatabase(temporaryDatabase);
    }
    return DatabaseUser.error(FILE_MOUNT_ERROR);
  }

  static String recoverPasswordFromHash(String expectedHash) {
    for (String candidate : COMMON_PASSWORDS) {
      if (BCrypt.checkpw(candidate, expectedHash)) {
        return candidate;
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
