package de.amando.opsuchtchat.core.tab;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Messages about player heads (/skull): the server's answers to the player's own /skull and
 * server messages about heads. With the switch on they stay in the main tab even with server
 * messages off, also when the answer comes later than an ordinary reply.
 *
 * <p>Pure Java, so the filter check in the test sources can use it.</p>
 */
public final class SkullMessages {

  /** How long after the player's own /skull the server's messages count as its answer. */
  public static final long ANSWER_MILLIS = 10_000L;

  private static final Pattern COMMAND = Pattern.compile(
      "(?i)^/(skull|kopf|head)(?:\\s+(\\S+))?\\s*$");

  private static final Pattern HEAD_WORD = Pattern.compile(
      "(?iu)\\b(kopf|kopfes|köpfe|köpfen|skull|skulls|head|heads|schädel)\\b");

  private SkullMessages() {
  }

  /**
   * The player whose head a command asks for: the name, "" for the own head ("/skull"), or
   * {@code null} if it is no /skull command.
   *
   * @param command the sent command
   */
  public static String target(String command) {
    if (command == null) {
      return null;
    }
    Matcher matcher = COMMAND.matcher(command.trim());
    if (!matcher.matches()) {
      return null;
    }
    return matcher.group(2) == null ? "" : matcher.group(2);
  }

  /**
   * Whether a server message is about heads ("Du hast den Kopf von X erhalten").
   *
   * @param matchText the match text of the message
   */
  public static boolean isHeadMessage(String matchText) {
    return matchText != null && TabTemplate.SYSTEM.matches(matchText)
        && HEAD_WORD.matcher(matchText).find();
  }

  /**
   * Whether a message arriving at {@code now} answers the player's /skull for {@code target}
   * sent at {@code sentAt}: a server line (no chat, private or clan message) within
   * {@link #ANSWER_MILLIS} that talks about heads or names the player.
   *
   * @param matchText the match text of the message
   * @param now       when it arrived
   * @param sentAt    when the player sent /skull, 0 if never
   * @param target    the player whose head was asked for, "" for the own head
   */
  public static boolean isAnswer(String matchText, long now, long sentAt, String target) {
    if (sentAt <= 0L || now < sentAt || now - sentAt > ANSWER_MILLIS || matchText == null
        || !SystemMessages.isServerLine(matchText)) {
      return false;
    }
    if (HEAD_WORD.matcher(matchText).find()) {
      return true;
    }
    String name = target == null ? "" : target.replaceFirst("^[~.]", "");
    return name.length() >= 3
        && matchText.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT));
  }
}
