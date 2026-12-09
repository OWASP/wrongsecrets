package org.owasp.wrongsecrets.definitions;

/**
 * Optional blue "Your Task" box for one challenge. Omit the block to keep the category fallback.
 * Set {@code enabled: false} to hide the box for that challenge even when the global {@code
 * task_box_enabled} flag is on.
 *
 * @param enabled {@code null} inherits the global flag, {@code false} hides the box
 * @param where place the player should look, shown after "Find the secret hidden in"
 * @param whereHref optional link for {@code where}; only {@code https} URLs and site paths are used
 * @param lookFor what to look for, instead of the category-wide guess
 */
public record TaskBox(Boolean enabled, String where, String whereHref, String lookFor) {

  /**
   * Returns a link that is safe to put in the task box, or {@code null} when the configured value
   * is missing or not an {@code https} URL or a site path.
   *
   * @return href, or null
   */
  public String safeWhereHref() {
    if (whereHref == null) {
      return null;
    }
    String value = whereHref.trim();
    if (value.isEmpty()
        || value.indexOf('\r') >= 0
        || value.indexOf('\n') >= 0
        || value.indexOf(' ') >= 0) {
      return null;
    }
    if (value.startsWith("/") && !value.startsWith("//")) {
      return value;
    }
    if (value.startsWith("https://")) {
      return value;
    }
    return null;
  }

  /** Returns true when the challenge names a place to look. */
  public boolean hasWhere() {
    return where != null && !where.isBlank();
  }

  /** Returns true when the challenge names what to look for. */
  public boolean hasLookFor() {
    return lookFor != null && !lookFor.isBlank();
  }
}
