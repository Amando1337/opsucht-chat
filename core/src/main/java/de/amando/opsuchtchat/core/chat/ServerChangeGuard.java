package de.amando.opsuchtchat.core.chat;

/**
 * Keeps the tab chat when the player only changes the server (CB, farm world, lobby): the game
 * clears its own chat when it reconnects, and servers often send empty lines around joining.
 * Neither is a team member clearing the chat, so private messages and the rest must stay.
 *
 * <p>Such a clear (of the game, or by many empty lines) is only carried out a moment later, once
 * it is clear that no server change came with it: a change shortly before the clear or at any
 * time until the clear is due cancels it. Clears with a notice ("Der Chat wurde geleert") are not
 * handled here; they always count at once.</p>
 *
 * <p>The delay is counted in wall-clock time <em>and</em> in game ticks. Joining a big server
 * (the farm worlds) can freeze the game for several seconds while it reads the server's commands;
 * the server change is only reported after that. No ticks pass while the game is frozen, so the
 * clear still waits for it.</p>
 *
 * <p>Pure Java, so the filter check in the test sources can use it.</p>
 */
public final class ServerChangeGuard {

  /**
   * How long after joining a server or world a clear still belongs to the change. Any clear
   * outside of it (a team member, many empty lines) clears everything, so nothing old stays
   * readable.
   */
  public static final long WINDOW_MILLIS = 15_000L;

  /**
   * How long a clear waits for a server change to show up (the game clears its chat right before
   * it reports the change, and some servers send their empty lines before it).
   */
  public static final long CLEAR_DELAY_MILLIS = 5_000L;

  /** The same wait in game ticks (20 per second), so a frozen game does not shorten it. */
  public static final int CLEAR_DELAY_TICKS = 100;

  private long ticks;
  private long lastServerChange;
  private long pendingClear;
  private long pendingClearTick;

  /** One game tick passed. */
  public void tick() {
    this.ticks++;
  }

  /** The player left, joined or switched a server or world. */
  public void serverChanged(long now) {
    this.lastServerChange = now;
  }

  /**
   * Whether a server change belongs to a clear at {@code time}: it came at most
   * {@link #WINDOW_MILLIS} before it, or after it.
   */
  public boolean nearServerChange(long time) {
    return this.lastServerChange > 0L
        && (this.lastServerChange >= time || time - this.lastServerChange <= WINDOW_MILLIS);
  }

  /**
   * The chat is to be cleared at {@code now} (by the game or by many empty lines). It is carried
   * out by {@link #dueClear} unless a server change belongs to it.
   */
  public void clearRequested(long now) {
    this.pendingClear = Math.max(this.pendingClear, now);
    this.pendingClearTick = this.ticks;
  }

  /** Whether a clear is waiting. */
  public boolean clearPending() {
    return this.pendingClear > 0L;
  }

  /**
   * The time up to which the tab chat is to be cleared now, or -1 if nothing is to be cleared
   * (no clear waiting, still waiting, or it came with a server change).
   *
   * @param now the current time
   */
  public long dueClear(long now) {
    if (this.pendingClear <= 0L
        || now - this.pendingClear < CLEAR_DELAY_MILLIS
        || this.ticks - this.pendingClearTick < CLEAR_DELAY_TICKS) {
      return -1L;
    }
    long time = this.pendingClear;
    this.pendingClear = 0L;
    return this.nearServerChange(time) ? -1L : time;
  }
}
