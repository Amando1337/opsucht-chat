package de.amando.opsuchtchat.core.advert;

import java.util.regex.Pattern;

/**
 * When to remind the player that an advert ("/werbung") is possible again: an interval after
 * joining OPSUCHT, then again every interval until the player sends "/werbung" themselves, which
 * starts the interval anew.
 *
 * <p>Only a timer: it never sends anything. Pure Java without LabyMod dependencies, so the filter
 * check in the test sources can use it.</p>
 */
public final class AdvertTimer {

  private static final Pattern ADVERT_COMMAND =
      Pattern.compile("^\s*/werbung(\s|$)", Pattern.CASE_INSENSITIVE);

  // When the next reminder is due; 0 = not running (not on OPSUCHT or turned off).
  private long dueMillis;

  /**
   * Whether the message the player sends is an advert.
   *
   * @param message the sent message or command
   * @return true for "/werbung" with or without text
   */
  public static boolean isAdvertCommand(String message) {
    return message != null && ADVERT_COMMAND.matcher(message).find();
  }

  /**
   * Called regularly (every game tick).
   *
   * @param active         whether reminders are on and the player is on OPSUCHT
   * @param now            the current time in milliseconds
   * @param intervalMillis the time between reminders
   * @return true if a reminder is due now
   */
  public boolean update(boolean active, long now, long intervalMillis) {
    if (!active) {
      this.dueMillis = 0L;
      return false;
    }
    if (this.dueMillis == 0L) {
      // Just joined OPSUCHT (or turned the reminder on): first reminder after one interval.
      this.dueMillis = now + intervalMillis;
      return false;
    }
    if (now < this.dueMillis) {
      return false;
    }
    this.dueMillis = now + intervalMillis;
    return true;
  }

  /**
   * The player sent an advert: the next reminder comes one interval from now.
   */
  public void advertSent(long now, long intervalMillis) {
    if (this.dueMillis != 0L) {
      this.dueMillis = now + intervalMillis;
    }
  }
}
