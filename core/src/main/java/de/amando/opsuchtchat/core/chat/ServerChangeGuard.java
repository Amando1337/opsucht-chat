package de.amando.opsuchtchat.core.chat;

/**
 * Keeps the tab chat when the player only changes the server (CB, farm world, lobby): the game
 * clears its own chat when it reconnects, and servers often send empty lines on joining. Neither
 * is a team member clearing the chat, so private messages and the rest must stay.
 *
 * <p>A clear of the game is carried out a moment later, once it is clear that no server change
 * caused it. Clears with a notice ("Der Chat wurde geleert") always count.</p>
 *
 * <p>Pure Java, so the filter check in the test sources can use it.</p>
 */
public final class ServerChangeGuard {

  /**
   * Only this short time after joining a server or world are empty lines and the game's own
   * clear ignored. Any clear outside of it (a team member, many empty lines) clears everything,
   * so nothing old stays readable.
   */
  public static final long WINDOW_MILLIS = 15_000L;

  /**
   * How long a clear of the game waits for a server change to show up (the game clears its chat
   * right before it reports the change).
   */
  public static final long CLEAR_DELAY_MILLIS = 4_000L;

  private long lastServerChange;
  private long pendingClear;

  /** The player left, joined or switched a server or world. */
  public void serverChanged(long now) {
    this.lastServerChange = now;
  }

  /** Whether {@code time} is so close to a server change that a clear belongs to it. */
  public boolean nearServerChange(long time) {
    return this.lastServerChange > 0L
        && time - this.lastServerChange <= WINDOW_MILLIS
        && this.lastServerChange - time <= CLEAR_DELAY_MILLIS;
  }

  /**
   * Whether a clear by empty lines in this message is ignored: only right after joining a server
   * or world, and never for a clear notice ("Der Chat wurde geleert").
   *
   * @param now       when the message arrived
   * @param plainText the plain text of the message
   */
  public boolean ignoresClear(long now, String plainText) {
    return this.nearServerChange(now) && !ChatText.isClearNotice(plainText);
  }

  /** The game cleared its chat at {@code now}. */
  public void clearRequested(long now) {
    this.pendingClear = now;
  }

  /**
   * The time up to which the tab chat is to be cleared now, or -1 if nothing is to be cleared
   * (no clear waiting, still waiting, or it came from a server change).
   *
   * @param now the current time
   */
  public long dueClear(long now) {
    if (this.pendingClear <= 0L || now - this.pendingClear < CLEAR_DELAY_MILLIS) {
      return -1L;
    }
    long time = this.pendingClear;
    this.pendingClear = 0L;
    return this.nearServerChange(time) ? -1L : time;
  }
}
