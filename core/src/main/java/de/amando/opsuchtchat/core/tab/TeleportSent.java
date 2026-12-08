package de.amando.opsuchtchat.core.tab;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The player's own teleport requests (/tpa Name, /tpahere Name): the server's answers within
 * {@link #ANSWER_MILLIS} count as part of the request and follow the TPA switch.
 *
 * <p>Pure Java, so the filter check in the test sources can use it.</p>
 */
public final class TeleportSent {

  /** How long after the player's own /tpa the server's messages count as its answer. */
  public static final long ANSWER_MILLIS = 10_000L;

  /** How long to wait for the server's answer before the addon notes the request itself. */
  public static final long LOCAL_NOTE_MILLIS = 2_000L;

  private static final Pattern COMMAND = Pattern.compile(
      "(?i)^/(tpa|tpahere|tpahier|tpask|tpr|tprequest|call)\\s+(\\S+)\\s*$");

  private static final Pattern TELEPORT_TEXT = Pattern.compile(
      "(?iu)(teleport|anfrage|\\btpa"
          // The command cooldown ("Warte eine Sekunde, bevor du einen weiteren Command
          // ausführen kannst!"): the request did not go out, so no "TPA sent" note.
          + "|bevor du|\\bwarte|\\bcommand|\\bbefehl)");

  private TeleportSent() {
  }

  /**
   * The player a teleport request command goes to, or {@code null} if it is none.
   *
   * @param command the sent command
   */
  public static String target(String command) {
    if (command == null) {
      return null;
    }
    Matcher matcher = COMMAND.matcher(command.trim());
    return matcher.matches() ? matcher.group(2) : null;
  }

  /**
   * Whether a message arriving at {@code now} answers the player's /tpa to {@code target} sent
   * at {@code sentAt}: a server line (no chat, private or clan message) within
   * {@link #ANSWER_MILLIS} that names the player or talks about teleporting.
   *
   * @param matchText the match text of the message
   * @param now       when it arrived
   * @param sentAt    when the player sent /tpa, 0 if never
   * @param target    the player the request went to
   */
  public static boolean isAnswer(String matchText, long now, long sentAt, String target) {
    if (sentAt <= 0L || now < sentAt || now - sentAt > ANSWER_MILLIS || matchText == null
        || !SystemMessages.isServerLine(matchText)) {
      return false;
    }
    if (TELEPORT_TEXT.matcher(matchText).find()) {
      return true;
    }
    String name = target == null ? "" : target.replaceFirst("^[~.]", "");
    return name.length() >= 3
        && matchText.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT));
  }
}
