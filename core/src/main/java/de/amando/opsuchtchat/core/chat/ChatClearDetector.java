package de.amando.opsuchtchat.core.chat;

/**
 * Notices when the server clears the chat, so the tab chat forgets everything before, like the
 * normal chat: a team member who clears the chat must be able to rely on old messages being gone,
 * also in the tab chat's history and tabs.
 *
 * <p>Servers clear the chat by sending many empty lines, often followed by a notice like "Der Chat
 * wurde von ... geleert". Both are recognised: at least {@link #BLANK_LINES_FOR_CLEAR} empty lines
 * in a row (one message or many, each within {@link #BLANK_RUN_MILLIS} of the last), or a notice
 * line ({@link ChatText#isClearNotice}). Empty lines themselves are never stored.</p>
 *
 * <p>Has no LabyMod dependencies, so the filter check can use it directly.</p>
 */
public final class ChatClearDetector {

  /**
   * Empty lines in a row that count as clearing the chat.
   */
  public static final int BLANK_LINES_FOR_CLEAR = 20;

  /**
   * Longest pause between empty lines that still belong to the same run.
   */
  public static final long BLANK_RUN_MILLIS = 2000L;

  /**
   * What to do with a received message.
   */
  public enum Result {
    /** Store the message. */
    KEEP,
    /** Empty message: do not store it. */
    DROP,
    /** The chat was cleared: forget everything, do not store this empty message. */
    CLEAR_AND_DROP,
    /** The chat was cleared: forget everything, then store this message (the notice). */
    CLEAR_AND_KEEP
  }

  private int blankRun;
  private long lastBlankMillis;
  private boolean runCleared;

  /**
   * @param plainText the plain text of the received message
   * @param now       the receive time in milliseconds
   * @return what to do with the message
   */
  public Result check(String plainText, long now) {
    if (now - this.lastBlankMillis > BLANK_RUN_MILLIS) {
      this.blankRun = 0;
      this.runCleared = false;
    }

    if (ChatText.isBlankText(plainText)) {
      this.blankRun += ChatText.lineCount(plainText);
      this.lastBlankMillis = now;
      if (this.blankRun >= BLANK_LINES_FOR_CLEAR && !this.runCleared) {
        this.runCleared = true;
        return Result.CLEAR_AND_DROP;
      }
      return Result.DROP;
    }

    boolean blankClear = !this.runCleared
        && this.blankRun + ChatText.leadingBlankLines(plainText) >= BLANK_LINES_FOR_CLEAR;
    this.blankRun = 0;
    this.runCleared = false;
    return blankClear || ChatText.isClearNotice(plainText) ? Result.CLEAR_AND_KEEP : Result.KEEP;
  }
}
