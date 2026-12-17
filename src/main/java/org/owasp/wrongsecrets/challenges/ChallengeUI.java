package org.owasp.wrongsecrets.challenges;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Getter;
import org.apache.commons.io.FilenameUtils;
import org.owasp.wrongsecrets.RuntimeEnvironment;
import org.owasp.wrongsecrets.ScoreCard;
import org.owasp.wrongsecrets.definitions.ChallengeDefinition;
import org.owasp.wrongsecrets.definitions.Difficulty;
import org.owasp.wrongsecrets.definitions.Environment;
import org.owasp.wrongsecrets.definitions.Navigator;
import org.owasp.wrongsecrets.definitions.Sources.ChallengeSource;
import org.owasp.wrongsecrets.definitions.TaskBox;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.io.ClassPathResource;

/** Wrapper class to move logic from Thymeleaf to keep logic in code instead of the html file. */
@Getter
public class ChallengeUI {

  /**
   * Cache of classpath file existence results so that we only hit the filesystem once per unique
   * locale-specific filename across all requests.
   */
  private static final ConcurrentHashMap<String, Boolean> LOCALIZED_FILE_EXISTS_CACHE =
      new ConcurrentHashMap<>();

  private static final Map<DifficultyKey, DifficultyUI> DIFFICULTY_UI_CACHE =
      new ConcurrentHashMap<>();

  private final DifficultyUI difficultyUI;
  private final List<Environment> environments;
  private final Navigator navigation;
  private final String runtimeEnvironmentCategory;

  private record DifficultyKey(int level, int totalOfDifficultyLevels) {}

  private record DifficultyUI(String minimal, String scale) {}

  private static final String REPOSITORY_WHERE = "the WrongSecrets repository";
  private static final String REPOSITORY_HREF = "https://github.com/OWASP/wrongsecrets";

  private final ChallengeDefinition challengeDefinition;
  private final ScoreCard scoreCard;
  private final RuntimeEnvironment runtimeEnvironment;
  private final List<Difficulty> difficulties;
  private final boolean taskBoxEnabled;

  private ChallengeUI(
      ChallengeDefinition challengeDefinition,
      ScoreCard scoreCard,
      RuntimeEnvironment runtimeEnvironment,
      List<Difficulty> difficulties,
      List<Environment> environments,
      Navigator navigation,
      DifficultyUI difficultyUI,
      String runtimeEnvironmentCategory,
      boolean taskBoxEnabled) {
    this.challengeDefinition = challengeDefinition;
    this.scoreCard = scoreCard;
    this.runtimeEnvironment = runtimeEnvironment;
    this.difficulties = difficulties;
    this.environments = environments;
    this.navigation = navigation;
    this.difficultyUI = difficultyUI;
    this.runtimeEnvironmentCategory = runtimeEnvironmentCategory;
    this.taskBoxEnabled = taskBoxEnabled;
  }

  /**
   * Converts the name of the class into the challenge name.
   *
   * @return String with name of the challenge.
   */
  public String getName() {
    return challengeDefinition.name().name();
  }

  /**
   * gives back the number of the challenge.
   *
   * @return the html friendly shortName name for the challenge
   */
  public String getLink(ChallengeDefinition definition) {
    return definition.name().shortName();
  }

  public String getLink() {
    return getLink(this.challengeDefinition);
  }

  /**
   * Returns the tech used for a challenge.
   *
   * @return string with tech.
   */
  public String getTech() {
    return challengeDefinition.category().category();
  }

  /**
   * Whether the blue task box is shown. The global {@code task_box_enabled} flag hides every box. A
   * challenge hides its own box with {@code task-box.enabled: false}.
   *
   * @return true when the box should render
   */
  public boolean isTaskBoxVisible() {
    if (!taskBoxEnabled) {
      return false;
    }
    TaskBox box = challengeDefinition.taskBox();
    return box == null || box.enabled() == null || box.enabled();
  }

  /**
   * Place named in the task box. Configured per challenge, otherwise the repository.
   *
   * @return where to look
   */
  public String getTaskWhere() {
    TaskBox box = challengeDefinition.taskBox();
    if (box != null && box.hasWhere()) {
      return box.where();
    }
    return REPOSITORY_WHERE;
  }

  /**
   * Link for {@link #getTaskWhere()}. Only https URLs and site paths from configuration are
   * returned. The repository fallback is https.
   *
   * @return href, or null when the place should not be a link
   */
  public String getTaskWhereHref() {
    TaskBox box = challengeDefinition.taskBox();
    if (box == null) {
      return REPOSITORY_HREF;
    }
    return box.safeWhereHref();
  }

  /**
   * True when {@link #getTaskWhereHref()} leaves the application.
   *
   * @return true for https links
   */
  public boolean isTaskWhereExternal() {
    String href = getTaskWhereHref();
    return href != null && href.startsWith("https://");
  }

  /**
   * What the task box tells the player to look for. A configured challenge replaces the category
   * guess.
   *
   * @return look-for text
   */
  public String getLookForHint() {
    TaskBox box = challengeDefinition.taskBox();
    if (box != null && box.hasLookFor()) {
      return box.lookFor();
    }
    return categoryLookFor();
  }

  private String categoryLookFor() {
    return switch (getTech()) {
      case "Intro" -> "Configuration files, source code, or documentation.";
      case "Git" -> "Commit history, branches, or git configuration.";
      case "Docker" -> "Dockerfiles, docker-compose files, or container environment variables.";
      case "Configmaps", "Secrets", "Vault", "CSI-Driver" ->
          "Kubernetes manifests, ConfigMaps, Secrets, or Vault configurations.";
      case "Terraform", "IAM privilege escalation" ->
          "Cloud infrastructure settings, Terraform files, or IAM policies.";
      case "Logging" -> "Application logs or system output.";
      case "CI/CD" -> "Pipeline configurations or build scripts.";
      case "Password Manager" -> "Password manager entries or credentials.";
      case "Cryptography" -> "Cryptographic keys, algorithms, or encoded strings.";
      case "Binary" -> "Binary files, decompiled code, or executable strings.";
      case "Front-end" -> "JavaScript code, HTML source, or browser storage.";
      case "Web3" -> "Smart contracts or blockchain transactions.";
      case "Documentation" -> "Project documentation or comments.";
      case "AI" -> "AI prompts, model configurations, or chat history.";
      default ->
          "Configuration files, source code, environment variables, Docker files, or cloud"
              + " infrastructure related to this challenge.";
    };
  }

  /**
   * Returns the number of the next challenge (e.g current+1).
   *
   * @return int with next challenge number.
   */
  public String next() {
    return navigation.next().map(this::getLink).orElse(null);
  }

  /**
   * Returns the short name of the previous challenge.
   *
   * @return int with previous challenge number.
   */
  public String previous() {
    return navigation.previous().map(this::getLink).orElse(null);
  }

  private String documentation(Function<ChallengeSource, String> extractor) {
    if (runtimeEnvironment.canRun(challengeDefinition)) {
      return challengeDefinition.source(runtimeEnvironment).map(extractor).orElse("");
    } else {
      // We cannot run the challenge but showing documentation should still be possible
      return extractor.apply(challengeDefinition.sources().getFirst());
    }
  }

  /**
   * Resolves a locale-specific filename if available, falling back to the default (English) file.
   * Checks both the raw .adoc source (used in dev mode) and the pre-compiled .html (used in
   * production). If neither locale-specific file exists, the original filename is returned so the
   * English content is shown. Results are cached to avoid repeated classpath lookups. Must be
   * called at render time as {@link ChallengeUI} instances are cached across requests.
   *
   * @param defaultFileName the default (English) file path, e.g. "explanations/challenge1.adoc"
   * @return locale-specific filename if it exists, otherwise the default filename
   */
  private String localizeFileName(String defaultFileName) {
    if (defaultFileName == null || defaultFileName.isEmpty()) {
      return defaultFileName;
    }
    var locale = LocaleContextHolder.getLocale();
    if (locale.getLanguage().isEmpty() || "en".equals(locale.getLanguage())) {
      return defaultFileName;
    }
    String ext = FilenameUtils.getExtension(defaultFileName);
    String base = FilenameUtils.removeExtension(defaultFileName);
    String suffix = "_" + locale.getLanguage();
    String localizedAdoc = base + suffix + (ext.isEmpty() ? "" : "." + ext);
    String localizedHtml = base + suffix + ".html";
    boolean exists =
        LOCALIZED_FILE_EXISTS_CACHE.computeIfAbsent(
            localizedAdoc,
            key ->
                new ClassPathResource(key).exists()
                    || new ClassPathResource(localizedHtml).exists());
    return exists ? localizedAdoc : defaultFileName;
  }

  /**
   * Returns filename of the explanation of the challenge, locale-aware with English fallback.
   *
   * @return String with filename.
   */
  public String getExplanation() {
    return localizeFileName(documentation(s -> s.explanation().fileName()));
  }

  /**
   * Returns filename of the hints for the challenge, locale-aware with English fallback.
   *
   * @return String with filename.
   */
  public String getHint() {
    return localizeFileName(documentation(s -> s.hint().fileName()));
  }

  /**
   * Returns filename of the reasons of the challenge, locale-aware with English fallback.
   *
   * @return String with filename.
   */
  public String getReason() {
    return localizeFileName(documentation(s -> s.reason().fileName()));
  }

  /**
   * String providing the minimal required env. Used in homescreen.
   *
   * @return String with required env.
   */
  public String requiredEnv() {
    return challengeDefinition.supportedEnvironments().stream()
        .map(Environment::name)
        .limit(1)
        .collect(Collectors.joining())
        .toUpperCase();
  }

  /**
   * Returns the difficulty level in stars on a full scale, for example for level NORMAL it will
   * return "★★☆☆☆".
   *
   * @return stars
   */
  public String getStarsOnScale() {
    return difficultyUI.scale();
  }

  /**
   * Used to setup the label for the link to the challenge on the homescreen return "challenge
   * 1(_disabled)(_solveD)-link".
   *
   * @return label
   */
  public String getDataLabel() {
    String label = challengeDefinition.name().shortName().trim().toLowerCase();
    if (!this.isChallengeEnabled()) {
      label = label + "_disabled";
    }
    if (challengeCompleted()) {
      label = label + "_completed";
    }
    label = label + "-link";
    return label;
  }

  /**
   * Used to return whether the challenge is completed or not.
   *
   * @return boolean
   */
  public boolean challengeCompleted() {
    if (!runtimeEnvironment.runtimeInCTFMode()) {
      return scoreCard.getChallengeCompleted(challengeDefinition);
    }
    return false;
  }

  /**
   * Returns the difficulty level in stars, for example for level NORMAL it will return "☆☆".
   *
   * @return stars
   */
  public String getStars() {
    return difficultyUI.minimal();
  }

  /**
   * checks whether challenge is enabled based on used runtimemode and CTF enablement.
   *
   * @return boolean true if the challenge can run.
   */
  public boolean isChallengeEnabled() {
    if (runtimeEnvironment.runtimeInCTFMode()) {
      return runtimeEnvironment.canRun(challengeDefinition) && challengeDefinition.ctf().enabled();
    }
    return runtimeEnvironment.canRun(challengeDefinition);
  }

  public String getUiSnippet() {
    return challengeDefinition
        .source(runtimeEnvironment)
        .map(ChallengeSource::uiSnippet)
        .orElse("");
  }

  private static String calculateRuntimeEnvironmentCategory(
      ChallengeDefinition challengeDefinition, List<Environment> environments) {
    var challengeEnvironmentsOverviewNames =
        challengeDefinition.supportedEnvironments().stream().map(Environment::overview).toList();
    if (challengeEnvironmentsOverviewNames.size() == 1) {
      return challengeEnvironmentsOverviewNames.getFirst();
    } else {
      // Now if we have multiple we select the lowest one for our global environment definition
      var allEnvironmentsOverviewNames = environments.stream().map(Environment::overview).toList();
      return allEnvironmentsOverviewNames.stream()
          .filter(challengeEnvironmentsOverviewNames::contains)
          .findFirst()
          .orElse("Unknown");
    }
  }

  public static ChallengeUI toUI(
      ChallengeDefinition definition,
      ScoreCard scoreCard,
      RuntimeEnvironment environment,
      List<Difficulty> difficulties,
      List<Environment> environments,
      Navigator navigation,
      boolean taskBoxEnabled) {
    int difficulty = definition.difficulty(difficulties);
    var difficultyUI =
        DIFFICULTY_UI_CACHE.computeIfAbsent(
            new DifficultyKey(difficulty, difficulties.size()),
            key -> {
              String fullScale =
                  "★".repeat(key.level()) + "☆".repeat(key.totalOfDifficultyLevels());
              return new DifficultyUI(
                  "☆".repeat(key.level()), fullScale.substring(0, key.totalOfDifficultyLevels()));
            });
    String runtimeEnvironmentCategory =
        calculateRuntimeEnvironmentCategory(definition, environments);
    return new ChallengeUI(
        definition,
        scoreCard,
        environment,
        difficulties,
        environments,
        navigation,
        difficultyUI,
        runtimeEnvironmentCategory,
        taskBoxEnabled);
  }
}
