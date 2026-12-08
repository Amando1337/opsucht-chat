package de.amando.opsuchtchat.core.tab;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Real names of nicked players ("~daBinne"), learned from the server's answer after the player
 * clicked a nick or typed /realname. Kept only in memory until the player leaves the server.
 *
 * <p>The addon never asks the server by itself: {@link #expect(String, long)} is only called for
 * the player's own click or command.</p>
 *
 * <p>Pure Java, so the filter check in the test sources can use it.</p>
 */
public final class RealNames {

  /** How long after the click or command the server's answer is expected. */
  public static final long ANSWER_MILLIS = 10_000L;

  private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

  /** Commands that ask for a real name; the nick is their first argument. */
  private static final Pattern COMMAND = Pattern.compile(
      "(?i)^/(realname|realnick|whois|nickinfo|echtername)\\s+~?([A-Za-z0-9_]{1,16})");

  /** Answers that tell there is no real name. */
  private static final Pattern NO_ANSWER = Pattern.compile(
      "(?iu)(nicht genickt|nicht gefunden|nicht online|kein(en)? nick|existiert nicht|unbekannt)");

  private static final Set<String> NOT_NAMES = Set.of(
      "der", "die", "das", "des", "dem", "den", "ein", "eine", "einer", "echte", "echter",
      "echten", "name", "namen", "von", "ist", "lautet", "heisst", "spieler", "realname",
      "opsucht", "nick", "nickname", "genickt", "als", "hat", "sein", "seine", "ihr", "ihre",
      "the", "real", "and", "und", "mit", "wirklich", "eigentlich", "nicht", "kein", "keine",
      "gefunden", "online", "offline", "hinter", "steckt", "verbirgt", "sich", "klicke", "info",
      "freunde", "clan", "platin", "premium", "player", "team", "dieser", "diesem");

  private final Map<String, String> names = new HashMap<>();
  private String pendingNick;
  private long pendingSince;
  private int revision;

  /**
   * The nick a real-name command or click asks about, or {@code null} if it does not ask.
   *
   * @param command the command, like "/realname ~daBinne"
   * @return the nick without "~"
   */
  public static String askedNick(String command) {
    if (command == null) {
      return null;
    }
    Matcher matcher = COMMAND.matcher(command.trim());
    return matcher.find() ? matcher.group(2) : null;
  }

  /**
   * The last word of a click command that can be a player name ("/rn ~daBinne" gives
   * "daBinne"), for nick clicks whose command is not known.
   *
   * @param command the click command
   * @return the name, or {@code null} if the command has no argument
   */
  public static String lastName(String command) {
    if (command == null) {
      return null;
    }
    String[] words = command.trim().split("\\s+");
    if (words.length < 2) {
      return null;
    }
    String last = words[words.length - 1];
    if (last.startsWith("~")) {
      last = last.substring(1);
    }
    return last.matches("[A-Za-z0-9_]{1,16}") ? last : null;
  }

  /**
   * The player asked for the real name of a nick (own click or command): the next server message
   * about it within {@link #ANSWER_MILLIS} is read as the answer.
   *
   * @param nick the nick, with or without "~"
   * @param now  the current time
   */
  public void expect(String nick, long now) {
    if (nick == null) {
      return;
    }
    String clean = nick.trim();
    if (clean.startsWith("~")) {
      clean = clean.substring(1);
    }
    if (clean.isEmpty()) {
      return;
    }
    this.pendingNick = clean;
    this.pendingSince = now;
  }

  /** Whether an answer is expected at {@code now}. */
  public boolean isExpecting(long now) {
    return this.pendingNick != null && now >= this.pendingSince
        && now - this.pendingSince <= ANSWER_MILLIS;
  }

  /**
   * Reads a received message as the answer to the last question, if one is expected.
   *
   * @param matchText the match text of the message
   * @param now       when it arrived
   * @return the learned real name, or {@code null} if the message is no answer
   */
  public String learn(String matchText, long now) {
    if (!this.isExpecting(now) || matchText == null) {
      return null;
    }
    String nick = this.pendingNick;
    int at = indexOfName(matchText, nick);
    if (at < 0) {
      return null;
    }
    if (NO_ANSWER.matcher(matchText).find()) {
      this.pendingNick = null;
      return null;
    }
    String real = firstName(matchText.substring(at + nick.length()), nick);
    if (real == null) {
      real = firstName(matchText.substring(0, at), nick);
    }
    if (real == null) {
      return null;
    }
    this.pendingNick = null;
    String previous = this.names.put(nick.toLowerCase(Locale.ROOT), real);
    if (!real.equals(previous)) {
      this.revision++;
    }
    return real;
  }

  /**
   * The real name of a nick, or {@code null} if it is not known.
   *
   * @param nick the nick without "~"
   */
  public String realName(String nick) {
    return nick == null ? null : this.names.get(nick.toLowerCase(Locale.ROOT));
  }

  public boolean isEmpty() {
    return this.names.isEmpty();
  }

  /** Changes whenever a real name was learned or all were forgotten. */
  public int revision() {
    return this.revision;
  }

  /** Forgets everything (left the server). */
  public void clear() {
    if (!this.names.isEmpty()) {
      this.revision++;
    }
    this.names.clear();
    this.pendingNick = null;
  }

  /** Position of {@code name} as a whole word in {@code text}, ignoring case, or -1. */
  private static int indexOfName(String text, String name) {
    Matcher matcher = Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(name)
        + "(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE).matcher(text);
    return matcher.find() ? matcher.start() : -1;
  }

  private static String firstName(String text, String nick) {
    Matcher matcher = NAME.matcher(text);
    while (matcher.find()) {
      int start = matcher.start();
      int end = matcher.end();
      // Whole words only, no nicks ("~Name") and no words of the sentence.
      if (start > 0 && isNameChar(text.charAt(start - 1))
          || end < text.length() && isNameChar(text.charAt(end))
          || start > 0 && text.charAt(start - 1) == '~') {
        continue;
      }
      String word = matcher.group();
      if (word.equalsIgnoreCase(nick) || NOT_NAMES.contains(word.toLowerCase(Locale.ROOT))) {
        continue;
      }
      return word;
    }
    return null;
  }

  private static boolean isNameChar(char c) {
    return c == '_' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9'
        || Character.isLetter(c);
  }
}
