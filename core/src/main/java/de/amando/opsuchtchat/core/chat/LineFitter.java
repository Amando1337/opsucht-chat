package de.amando.opsuchtchat.core.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Leaves out the lines of a message that only contain "&raquo;" (OPSUCHT's frame around player
 * messages), before the message is wrapped to the chat width.
 *
 * <p>Works on the message's own lines (split at line breaks only, not yet wrapped). The time in
 * front of a left-out first line ("[17:14] &raquo;") moves to the next line. The caller then joins
 * the kept lines and wraps the whole message once, so a line is never wider than the chat and
 * no single word is left on a line of its own ("&hellip; &raquo;" / "na" / "willkommen &hellip;").</p>
 *
 * <p>Pure Java, so the filter check in the test sources can use it.</p>
 */
public final class LineFitter {

  private static final Pattern LINE_TIME = Pattern.compile("^\\[\\d{2}:\\d{2}] ");

  private LineFitter() {
  }

  /**
   * Returns the lines without frame lines, or {@code lines} itself if there are none to leave out.
   *
   * @param lines      the message's own lines (split at line breaks only)
   * @param timestamps whether the first line starts with the time "[HH:mm] "
   * @param plain      the plain text of a line
   * @param withTime   puts the time in front of a line
   * @param <T>        the line type
   * @return the kept lines; {@code lines} itself if nothing was left out or nothing would remain
   */
  public static <T> List<T> withoutFrameLines(
      List<T> lines,
      boolean timestamps,
      Function<T, String> plain,
      BiFunction<String, T, T> withTime
  ) {
    if (lines.size() < 2) {
      return lines;
    }
    List<T> kept = new ArrayList<>(lines.size());
    String carriedTime = null;
    for (int i = 0; i < lines.size(); i++) {
      T line = lines.get(i);
      String text = plain.apply(line);
      String time = null;
      if (i == 0 && timestamps) {
        Matcher matcher = LINE_TIME.matcher(text);
        if (matcher.find()) {
          time = matcher.group();
          text = text.substring(matcher.end());
        }
      }
      if (ChatText.isFrameLine(text)) {
        if (time != null) {
          carriedTime = time;
        }
        continue;
      }
      if (carriedTime != null) {
        line = withTime.apply(carriedTime, line);
        carriedTime = null;
      }
      kept.add(line);
    }
    return kept.isEmpty() || kept.size() == lines.size() ? lines : kept;
  }
}
