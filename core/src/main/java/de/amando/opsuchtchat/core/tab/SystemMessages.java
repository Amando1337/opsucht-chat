package de.amando.opsuchtchat.core.tab;

import java.util.regex.Pattern;

/**
 * Hiding of server messages ("OPSUCHT &raquo; ...") when the player switched them off.
 *
 * <p>Answers to the player's own messages and commands stay visible ("Diesen Befehl gibt es
 * nicht!", teleport or advert confirmations): a server message within
 * {@link #OWN_REPLY_MILLIS} after the player sent something or closed a menu (e.g. the /sell
 * inventory) counts as such an answer. Money messages (/sell results, payments) have their
 * own switch. Tabs made
 * for server messages (template "OPSUCHT" or "Auktionshaus") still show them.</p>
 *
 * <p>Pure Java, so the filter check in the test sources can use it.</p>
 */
public final class SystemMessages {

  /** How long after a sent message or command server messages count as its answer. */
  public static final long OWN_REPLY_MILLIS = 3000L;

  /**
   * Money in server messages: amounts ("1.234$", "$ 50", "5k$") and
   * words like "verkauft", "erhalten", "Kontostand", "bezahlt", "überwiesen".
   */
  private static final Pattern MONEY = Pattern.compile(
      "\\d[\\d.,]*\\s*[kKmM]?\\s*\\$|\\$\\s*\\d|(?iu)\\b(verkauft|erhalten|kontostand|bezahlt"
          + "|überwiesen|gutgeschrieben)\\b");

  private static final Pattern FRIEND_REQUEST = Pattern.compile(
      "^FREUNDE\\s*[»>][\\s\\S]*(?iu)(freundschafts-?\\s*anfrage|anfrage)", Pattern.MULTILINE);

  /**
   * Commands that accept or deny a teleport request: /tpaccept, /tpaaccept, /tpyes, /tpy,
   * /tpdeny, /tpadeny, /tpno, /tpn.
   */
  private static final String TP_ANSWER = "/tpa?a?(accept|deny|yes|no|y|n)\\b";

  /** Words about teleporting: "teleportieren", "Teleportationsanfrage", "tpa", "/tpaccept". */
  private static final Pattern TELEPORT_WORD = Pattern.compile(
      "(?iu)(teleport|\\btp-?anfrage|\\btpa(here)?\\b|" + TP_ANSWER + ")");

  /**
   * Words that make it a request someone sent, not a tip like "Du möchtest dich zu einem Spieler
   * teleportieren? /tpa &lt;name&gt;".
   */
  private static final Pattern REQUEST_WORD = Pattern.compile(
      "(?iu)(anfrage|möchte sich|möchte, dass du|will sich|will, dass du|annehmen|ablehnen"
          + "|akzeptier|zu dir teleportieren|dich zu (ihm|ihr)|gesendet|geschickt|bittet"
          + "|teleportiert|" + TP_ANSWER + ")");

  /** Commands of the [Annehmen]/[Ablehnen] buttons of a teleport request. */
  private static final Pattern TELEPORT_BUTTON = Pattern.compile(
      "(?ium)^" + TP_ANSWER);

  /** How long after a teleport request its button lines ([Annehmen] [Ablehnen]) may come. */
  public static final long TELEPORT_FOLLOW_MILLIS = 1000L;

  /**
   * Whether the message comes from the server, not from a player: no private message, no player
   * or clan chat. Lines like "[Annehmen] [Ablehnen]" or a "»" frame are.
   *
   * @param matchText the match text of the message
   * @return true for a line of the server
   */
  public static boolean isServerLine(String matchText) {
    return matchText != null
        && !TabTemplate.MSG.matches(matchText)
        && !TabTemplate.PLAYER.matches(matchText)
        && !TabTemplate.CLAN.matches(matchText);
  }

  /** A server message about a finished pass task. */
  private static final Pattern PASS_DONE = Pattern.compile(
      "(?iu)^(OPSUCHT|PASS)\\s*[»>].*(\\b(pass|aufgabe|quest|mission)\\w*\\b.*"
          + "(abgeschlossen|geschafft|erledigt|fertig|vollendet)"
          + "|\\d[\\d.]*\\s*(pass-?)?xp\\b.*erhalten|erhalten.*\\d[\\d.]*\\s*(pass-?)?xp\\b)");

  /**
   * Whether the message is the server's note about a finished pass task, e.g. "OPSUCHT &raquo;
   * Du hast die Pass-Aufgabe Fichtenholz abbauen abgeschlossen".
   *
   * @param matchText the match text of the message
   * @return true for such a server message
   */
  public static boolean isPassTaskDone(String matchText) {
    return matchText != null && PASS_DONE.matcher(matchText).find();
  }

  /** How long after an announcement frame ("x──x INFO x──x") the lines belong to it. */
  public static final long ANNOUNCEMENT_MILLIS = 1500L;

  /** Words in the frame line of a team announcement. */
  private static final Pattern ANNOUNCEMENT_WORD = Pattern.compile(
      "(?iu)^(info|infos|achtung|warnung|wichtig|ankündigung|neustart|restart)$");

  private SystemMessages() {
  }

  /**
   * Whether the message is the frame line of a team announcement: a line of strikethrough
   * spaces, dashes or "x" around one word like "INFO", e.g. "x──────x INFO x──────x". The text
   * of the announcement follows in the next messages.
   *
   * @param matchText the match text of the message
   * @return true for such a frame line
   */
  public static boolean isAnnouncementFrame(String matchText) {
    if (matchText == null || matchText.indexOf('\n') >= 0) {
      return false;
    }
    StringBuilder letters = new StringBuilder();
    for (int i = 0; i < matchText.length(); i++) {
      char c = matchText.charAt(i);
      if (Character.isLetterOrDigit(c)) {
        letters.append(c);
      } else if (letters.length() > 0 && Character.isWhitespace(c)) {
        letters.append(' ');
      }
    }
    // The frame's "x" marks are no word: "x INFO x" is "INFO".
    String word = letters.toString().replaceAll("(?i)(^|\\s)x+(?=\\s|$)", " ").trim();
    return ANNOUNCEMENT_WORD.matcher(word).matches();
  }

  /**
   * Whether a server message arriving at {@code now} is an answer to the player's last sent
   * message or command.
   *
   * @param now      when the message arrived
   * @param lastSent when the player last sent something, 0 if never
   * @return true within {@link #OWN_REPLY_MILLIS} after sending
   */
  public static boolean isOwnReply(long now, long lastSent) {
    return lastSent > 0L && now >= lastSent && now - lastSent <= OWN_REPLY_MILLIS;
  }

  /**
   * Whether the message is a server message about the player's money, like the result of /sell.
   *
   * @param matchText the match text of the message
   * @return true for a server message with an amount or a word like "verkauft"
   */
  public static boolean isMoneyMessage(String matchText) {
    return TabTemplate.SYSTEM.matches(matchText) && MONEY.matcher(matchText).find();
  }

  /**
   * Whether the message is about friend requests: "FREUNDE &raquo; Du hast 1 offene
   * Freundschafts-Anfrage. Akzeptiere diese mit /freund", "FREUNDE &raquo; Luca hat dir eine
   * Freundschaftsanfrage gesendet" and the like.
   *
   * @param matchText the match text of the message
   * @return true for a "FREUNDE &raquo;" message that mentions a (friend) request, not for
   *     private messages
   */
  public static boolean isFriendRequest(String matchText) {
    // Private messages ("FREUNDE » [Luca -> Mir] Anfrage?") are never friend requests.
    return FRIEND_REQUEST.matcher(matchText).find() && !TabTemplate.MSG.matches(matchText);
  }

  /**
   * Whether the message is a teleport request from the server: "Luca möchte sich zu dir
   * teleportieren", /tpahere requests and the like, with their [Annehmen]/[Ablehnen] lines.
   * Player chat, clan chat and private messages that mention "tpa" are not.
   *
   * @param matchText the match text of the message
   * @return true for a server message about a teleport request
   */
  public static boolean isTeleportRequest(String matchText) {
    return isTeleportRequest(matchText, "");
  }

  /**
   * Like {@link #isTeleportRequest(String)}, also counting messages whose clickable parts accept
   * or deny a teleport request (the [Annehmen]/[Ablehnen] line, even as a message of its own).
   *
   * @param matchText     the match text of the message
   * @param clickCommands the commands of the message's click events, one per line
   * @return true for a server message about a teleport request
   */
  public static boolean isTeleportRequest(String matchText, String clickCommands) {
    boolean request = TELEPORT_BUTTON.matcher(clickCommands).find()
        || TELEPORT_WORD.matcher(matchText).find() && REQUEST_WORD.matcher(matchText).find();
    return request
        && !TabTemplate.MSG.matches(matchText)
        && !TabTemplate.PLAYER.matches(matchText)
        && !TabTemplate.CLAN.matches(matchText);
  }

  /**
   * Whether a tab hides the message. Money messages follow their own switch; other server
   * messages are hidden while server messages are off, unless they answer the player's own
   * action. Tabs made for server or auction messages show everything.
   *
   * @param showSystem whether server messages are switched on
   * @param showMoney  whether money messages are switched on
   * @param tab        the template of the tab
   * @param matchText  the match text of the message
   * @param ownReply   whether the message is an answer to the player's own message or command
   * @return true if the message is a server message the tab does not show
   */
  public static boolean hides(boolean showSystem, boolean showMoney, TabTemplate tab,
      String matchText, boolean ownReply) {
    if (tab == TabTemplate.SYSTEM || tab == TabTemplate.AUCTION
        || !TabTemplate.SYSTEM.matches(matchText)) {
      return false;
    }
    if (MONEY.matcher(matchText).find()) {
      return !showMoney;
    }
    return !showSystem && !ownReply;
  }
}
