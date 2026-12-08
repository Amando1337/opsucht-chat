package de.amando.opsuchtchat.core.chat;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain-text helpers for received messages. Has no LabyMod dependencies, so the filter check in
 * the test sources can use it directly.
 */
public final class ChatText {

  /**
   * A time prefix another mod or LabyMod put in front of a message, like "00:43:36 ", "[00:43] "
   * or "[00:43:36] ". The addon shows its own {@code [HH:mm]} instead.
   */
  private static final Pattern FOREIGN_TIMESTAMP = Pattern.compile(
      "^\\s*(?:\\[\\d{1,2}:\\d{2}(?::\\d{2})?]|\\d{1,2}:\\d{2}(?::\\d{2})?)\\s+"
  );

  /**
   * A private message: "[drachenluck -> Mir]" (received) or "[Du -> drachenluck]" (sent).
   */
  private static final Pattern PRIVATE_MESSAGE = Pattern.compile(
      "^FREUNDE\\s*[»>]\\s*\\[([^\\]\\n]*?)\\s*->\\s*([^\\]\\n]*?)\\s*]", Pattern.MULTILINE
  );

  /**
   * Player names in received lines, for the tab completion: the sender of "Rang | Name » text" and
   * "@CLAN | (cb5) Rang Name » text" (not nicknames with "~"), the friend in "FREUNDE » Name
   * spielt nun auf cb5" and the voter in "OPSUCHT » Name hat uns mit einem /vote unterstützt".
   */
  private static final Pattern[] PLAYER_NAME_PATTERNS = {
      Pattern.compile("^[^\\n»]*\\|[^\\n»]*?(?<![~\\w])(\\w{3,16})\\s*»", Pattern.MULTILINE),
      Pattern.compile("^FREUNDE\\s*»\\s*(\\w{3,16})\\s", Pattern.MULTILINE),
      Pattern.compile("^OPSUCHT\\s*»\\s*(\\w{3,16})\\s+hat\\s", Pattern.MULTILINE)
  };

  private static final Pattern PLAYER_NAME = Pattern.compile("\\w{3,16}");

  /**
   * Notices a server sends when a team member clears the chat. Add more here when a server words
   * it differently. Only checked on lines that are no player or private message.
   */
  private static final Pattern[] CLEAR_NOTICES = {
      Pattern.compile("chat\\s+wurde\\b.{0,40}?(geleert|gecleart|gelöscht|bereinigt|gecleared)",
          Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
      Pattern.compile("hat\\s+den\\s+chat\\b.{0,20}?(geleert|gecleart|gelöscht|bereinigt)",
          Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
      Pattern.compile("\\bchat\\s+(has\\s+been\\s+|was\\s+)?cleared\\b", Pattern.CASE_INSENSITIVE),
      Pattern.compile("\\bcleared\\s+the\\s+chat\\b", Pattern.CASE_INSENSITIVE)
  };

  // A line a player wrote: "Rang | Name » text" (also the clan chat).
  private static final Pattern PLAYER_LINE = Pattern.compile("^[^»]*\\|[^»]*»");

  private static final Pattern LAST_PLAYER_NAME = Pattern.compile("(?<![~\\w])(\\w{3,16})\\s*$");

  private static final char LINE_BREAK = 0x0A;

  // Characters a frame line may consist of, and how many of them.
  private static final String FRAME_ARROWS = "»>≫›";
  private static final int MAX_FRAME_ARROWS = 3;

  private static final String[] PRIVATE_MESSAGE_COMMANDS = {
      "/msg ", "/w ", "/tell ", "/whisper "
  };

  private ChatText() {
  }

  /**
   * How many characters at the start of the text are lines that only contain "»" (or nothing).
   * OPSUCHT frames player messages with such lines. Only full lines are counted, and only if real
   * text follows.
   *
   * @param text the plain text of a message
   * @return the length of the leading frame lines including their line breaks, 0 if there are none
   */
  public static int emptyFramePrefixLength(String text) {
    int length = 0;
    int lineStart = 0;
    int lineEnd = text.indexOf(LINE_BREAK);
    while (lineEnd >= 0 && isFrameLine(text.substring(lineStart, lineEnd))) {
      lineStart = lineEnd + 1;
      length = lineStart;
      lineEnd = text.indexOf(LINE_BREAK, lineStart);
    }
    return length;
  }

  /**
   * Where the lines at the end of the text that only contain "»" (or nothing) start, including the
   * line break before them.
   *
   * @param text the plain text of a message
   * @return the index to cut the text at, {@code text.length()} if there are no such lines
   */
  public static int emptyFrameSuffixStart(String text) {
    int start = text.length();
    int lineBreak = text.lastIndexOf(LINE_BREAK);
    while (lineBreak >= 0 && isFrameLine(text.substring(lineBreak + 1, start))) {
      start = lineBreak;
      lineBreak = lineBreak == 0 ? -1 : text.lastIndexOf(LINE_BREAK, lineBreak - 1);
    }
    return start;
  }

  /**
   * Whether every line of the text is only a frame ("»" or nothing), like the lone "»" lines
   * OPSUCHT sends around messages of the team and adverts.
   *
   * @param text the plain text of a message
   * @return true if there is nothing to read
   */
  public static boolean isOnlyFrameLines(String text) {
    int lineStart = 0;
    while (true) {
      int lineEnd = text.indexOf(LINE_BREAK, lineStart);
      String line = lineEnd < 0 ? text.substring(lineStart) : text.substring(lineStart, lineEnd);
      if (!isFrameLine(line)) {
        return false;
      }
      if (lineEnd < 0) {
        return true;
      }
      lineStart = lineEnd + 1;
    }
  }

  /**
   * The text for the troubleshooting log: line breaks as "\n" and every character outside of
   * printable ASCII and the usual German letters as "\\uXXXX", so invisible characters show up.
   *
   * @param text the plain text of a message
   * @return the escaped text
   */
  public static String escapeForLog(String text) {
    // German umlauts, sharp s and "»" stay readable in the log.
    String readable = "äöüÄÖÜß»";
    StringBuilder escaped = new StringBuilder(text.length() + 16);
    for (int i = 0; i < text.length(); i++) {
      char character = text.charAt(i);
      if (character == '\n') {
        escaped.append("\\n");
      } else if ((character >= ' ' && character < 0x7F) || readable.indexOf(character) >= 0) {
        escaped.append(character);
      } else {
        escaped.append(String.format(Locale.ROOT, "\\u%04X", (int) character));
      }
    }
    return escaped.toString();
  }

  /**
   * Whether a line is only a frame: nothing, or a few arrows ("»", ">>", "≫", "›"), ignoring every
   * kind of space (also non-breaking ones) and invisible formatting characters.
   */
  public static boolean isFrameLine(String line) {
    int arrows = 0;
    for (int i = 0; i < line.length(); i++) {
      char character = line.charAt(i);
      if (isInvisible(character)) {
        continue;
      }
      if (FRAME_ARROWS.indexOf(character) < 0 || ++arrows > MAX_FRAME_ARROWS) {
        return false;
      }
    }
    return true;
  }

  /**
   * The other player of a private message: "drachenluck" for "FREUNDE » [drachenluck -> Mir] hi"
   * and for "FREUNDE » [Du -> drachenluck] hi".
   *
   * @param matchText the match text of a message
   * @return the name, or {@code null} if the message is no private message
   */
  public static String privateMessagePartner(String matchText) {
    Matcher matcher = PRIVATE_MESSAGE.matcher(matchText);
    if (!matcher.find()) {
      return null;
    }
    String from = lastWord(matcher.group(1));
    String to = lastWord(matcher.group(2));
    if (isServer(from) || isServer(to)) {
      // Server advert shaped like a private message: "[OPSUCHT -> Mir] Psst...".
      return null;
    }
    String partner = isSelf(from) ? to : from;
    return partner.isEmpty() || isSelf(partner) ? null : partner;
  }

  /**
   * Fills the "{last}" placeholder of a send prefix. Without a known player the placeholder is
   * left out: "/msg {last} " becomes "/msg ", and the player types "Name message".
   *
   * @param prefix      the send prefix
   * @param placeholder the placeholder, "{last}"
   * @param partner     the last player of a private message, or {@code null}
   * @return the prefix to put in front of the message
   */
  public static String fillPlaceholder(String prefix, String placeholder, String partner) {
    if (!prefix.contains(placeholder)) {
      return prefix;
    }
    if (partner != null) {
      return prefix.replace(placeholder, partner);
    }
    String result = prefix.replace(placeholder, "");
    while (result.contains("  ")) {
      result = result.replace("  ", " ");
    }
    return result;
  }

  /**
   * Whether the text has a player name and a message after it ("Name text").
   *
   * @param text the typed text
   * @return true if there are at least two words
   */
  public static boolean hasNameAndMessage(String text) {
    String stripped = text.strip();
    int space = stripped.indexOf(' ');
    return space > 0 && !stripped.substring(space + 1).isBlank();
  }

  /**
   * The player a private message command is sent to: "drachenluck" for "/msg drachenluck hi" (also
   * "/w", "/tell", "/whisper").
   *
   * @param message the sent text
   * @return the name, or {@code null} if it is no private message command
   */
  public static String privateMessageTarget(String message) {
    String stripped = message.strip();
    String lower = stripped.toLowerCase(Locale.ROOT);
    for (String command : PRIVATE_MESSAGE_COMMANDS) {
      if (lower.startsWith(command)) {
        String rest = stripped.substring(command.length()).strip();
        int space = rest.indexOf(' ');
        String name = space < 0 ? rest : rest.substring(0, space);
        return name.isEmpty() || space < 0 ? null : name;
      }
    }
    return null;
  }

  /**
   * Adds the player names found in a received message to {@code names}, for the tab completion.
   *
   * @param matchText the match text of a message
   * @param names     where the names go
   */
  public static void collectPlayerNames(String matchText, Collection<String> names) {
    for (Pattern pattern : PLAYER_NAME_PATTERNS) {
      Matcher matcher = pattern.matcher(matchText);
      while (matcher.find()) {
        names.add(matcher.group(1));
      }
    }
    String partner = privateMessagePartner(matchText);
    if (partner != null && isPlayerName(partner)) {
      names.add(partner);
    }
  }

  /**
   * Whether a line of the message says that the chat was cleared ("Der Chat wurde von Steve
   * geleert", "Chat cleared"). Lines players wrote and private messages never count, so nobody
   * can clear the tab chat by writing such a sentence.
   *
   * @param plainText the plain text of a message
   * @return true if it is a clear notice of the server
   */
  public static boolean isClearNotice(String plainText) {
    int start = 0;
    while (start <= plainText.length()) {
      int end = plainText.indexOf(LINE_BREAK, start);
      if (end < 0) {
        end = plainText.length();
      }
      String line = matchText(plainText.substring(start, end));
      if (!PLAYER_LINE.matcher(line).find() && !PRIVATE_MESSAGE.matcher(line).find()) {
        for (Pattern notice : CLEAR_NOTICES) {
          if (notice.matcher(line).find()) {
            return true;
          }
        }
      }
      start = end + 1;
    }
    return false;
  }

  /**
   * How many lines the text has (one more than line breaks).
   */
  public static int lineCount(String text) {
    int count = 1;
    for (int i = 0; i < text.length(); i++) {
      if (text.charAt(i) == LINE_BREAK) {
        count++;
      }
    }
    return count;
  }

  /**
   * Whether the text shows nothing: only whitespace, other spaces (also non-breaking ones),
   * invisible formatting characters and the blank characters servers use for empty lines (braille
   * blank, Hangul fillers).
   */
  public static boolean isBlankText(String text) {
    for (int i = 0; i < text.length(); i++) {
      if (!isInvisible(text.charAt(i))) {
        return false;
      }
    }
    return true;
  }

  private static boolean isInvisible(char character) {
    return Character.isWhitespace(character) || Character.isSpaceChar(character)
        || Character.getType(character) == Character.FORMAT
        || character == '⠀' || character == 'ㅤ' || character == 'ᅟ'
        || character == 'ᅠ' || character == 'ﾠ';
  }

  /**
   * How many lines at the start of the text are empty (see {@link #isBlankText}).
   */
  public static int leadingBlankLines(String text) {
    int count = 0;
    int start = 0;
    int end = text.indexOf(LINE_BREAK);
    while (end >= 0 && isBlankText(text.substring(start, end))) {
      count++;
      start = end + 1;
      end = text.indexOf(LINE_BREAK, start);
    }
    return count;
  }

  /**
   * The input text after a click on a private message: the player in front ({@code head}, "Name "
   * or "/msg Name "), then the message typed so far. A player or command at the start of the old
   * text is replaced: "Steve hi" becomes "Alex hi", "/msg Steve hi" and "/r hi" keep "hi".
   *
   * @param head      the new start of the text, ending with a space
   * @param current   the text typed so far
   * @param plainText true if text without a command is a message (tabs without "/msg "), false if
   *                  its first word is a player name (tabs with "/msg ")
   * @return the new text
   */
  public static String replaceRecipient(String head, String current, boolean plainText) {
    String text = current.stripLeading();
    String body;
    String lower = text.toLowerCase(Locale.ROOT);
    String command = null;
    for (String candidate : PRIVATE_MESSAGE_COMMANDS) {
      if (lower.startsWith(candidate)) {
        command = candidate;
      }
    }
    if (command != null) {
      body = afterFirstWord(text.substring(command.length()).stripLeading());
    } else if (text.startsWith("/") || !plainText) {
      body = afterFirstWord(text);
    } else {
      body = text;
    }
    return head + body;
  }

  private static String afterFirstWord(String text) {
    int space = text.indexOf(' ');
    return space < 0 ? "" : text.substring(space + 1).stripLeading();
  }

  /**
   * Whether a send prefix is a private message command without a player, like "/msg ", so the
   * typed text must start with the name.
   *
   * @param prefix the resolved send prefix
   * @return true for "/msg ", "/w ", "/tell " and "/whisper "
   */
  public static boolean isPrivateMessageCommandWithoutName(String prefix) {
    String command = prefix.strip().toLowerCase(Locale.ROOT) + " ";
    for (String candidate : PRIVATE_MESSAGE_COMMANDS) {
      if (candidate.equals(command)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether the typed text is the reply command "/r" (with or without text after it), which the
   * server sends to the last player of a private message.
   *
   * @param text the typed text
   * @return true for "/r", "/r " and "/r text" (case ignored), false for "/rang" and others
   */
  public static boolean isReplyCommand(String text) {
    String lower = text.toLowerCase(Locale.ROOT);
    return lower.equals("/r") || lower.startsWith("/r ");
  }

  /**
   * The player name at the end of a tab list entry like "Spieler | Steve", or {@code null}.
   *
   * @param plainText the plain text of the shown name
   * @return the name or {@code null}
   */
  public static String lastPlayerName(String plainText) {
    if (plainText == null) {
      return null;
    }
    Matcher matcher = LAST_PLAYER_NAME.matcher(plainText);
    return matcher.find() ? matcher.group(1) : null;
  }

  /**
   * Whether the text can be a Minecraft player name (3 to 16 letters, digits or "_").
   */
  public static boolean isPlayerName(String text) {
    return text != null && PLAYER_NAME.matcher(text).matches();
  }

  private static boolean isServer(String name) {
    return "OPSUCHT".equalsIgnoreCase(name) || "Server".equalsIgnoreCase(name)
        || "System".equalsIgnoreCase(name);
  }

  private static boolean isSelf(String name) {
    return "Mir".equalsIgnoreCase(name) || "Du".equalsIgnoreCase(name)
        || "Me".equalsIgnoreCase(name) || "You".equalsIgnoreCase(name);
  }

  private static String lastWord(String text) {
    String stripped = text.strip();
    int space = Math.max(stripped.lastIndexOf(' '), stripped.lastIndexOf('|'));
    return stripped.substring(space + 1);
  }

  /**
   * How many characters at the start of the text are a foreign time prefix, including the spaces
   * around it.
   *
   * @param plainText the plain text of a message
   * @return the length of the prefix, 0 if there is none
   */
  public static int foreignTimestampLength(String plainText) {
    if (plainText == null || plainText.isEmpty()) {
      return 0;
    }
    Matcher matcher = FOREIGN_TIMESTAMP.matcher(plainText);
    return matcher.find() ? matcher.end() : 0;
  }

  /**
   * The text the tab filters run against: without a foreign time prefix and without leading
   * whitespace or empty lines.
   *
   * @param plainText the plain text of a message
   * @return the text to match
   */
  public static String matchText(String plainText) {
    if (plainText == null) {
      return "";
    }
    return plainText.substring(foreignTimestampLength(plainText)).stripLeading();
  }
}
