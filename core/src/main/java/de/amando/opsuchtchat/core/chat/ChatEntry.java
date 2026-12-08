package de.amando.opsuchtchat.core.chat;

import de.amando.opsuchtchat.core.tab.TabTemplate;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.format.NamedTextColor;

/**
 * One received chat message. Holds everything the renderer needs and caches the wrapped lines for
 * the last width it was rendered at, so wrapping only happens when the width or options change.
 */
public final class ChatEntry {

  private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

  private final Component component;
  private final String plainText;
  private final String matchText;
  private final String clickCommands;
  private final long timestamp;
  private final Component timestampedComponent;
  private final TabTemplate onlyFor;

  private List<Component> wrappedLines;
  private float wrappedWidth = -1.0F;
  private boolean wrappedWithTimestamp;
  private int wrappedTextRevision;
  private boolean ownReply;
  private boolean announcement;
  private boolean teleportRequest;
  private boolean skull;

  public ChatEntry(Component component, String plainText, long timestamp) {
    this(component, plainText, timestamp, null);
  }

  /**
   * @param onlyFor the only tabs that show this message (a note of the addon itself), or
   *                {@code null} to let the tab filters decide
   */
  public ChatEntry(Component component, String plainText, long timestamp, TabTemplate onlyFor) {
    this.onlyFor = onlyFor;
    this.component = component;
    this.plainText = plainText == null ? "" : plainText;
    this.matchText = ChatText.matchText(this.plainText);
    this.clickCommands = component == null ? "" : ChatComponents.clickCommands(component);
    this.timestamp = timestamp;

    String time = TIME_FORMAT.format(
        Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
    );
    this.timestampedComponent = Component.empty()
        .append(Component.text("[" + time + "] ", NamedTextColor.GRAY))
        .append(component);
  }

  /**
   * The tabs with this template show the message instead of the ones whose filters fit; the main
   * tab if there is no such tab. {@code null} for every received message.
   */
  public TabTemplate onlyFor() {
    return this.onlyFor;
  }

  public Component component() {
    return this.component;
  }

  public String plainText() {
    return this.plainText;
  }

  /**
   * The text the tab filters run against: the plain text without a foreign time prefix and without
   * leading whitespace or empty lines (see {@link ChatText#matchText(String)}).
   *
   * @return the text to match
   */
  public String matchText() {
    return this.matchText;
  }

  /** The values of the message's click events, one per line (see ChatComponents). */
  public String clickCommands() {
    return this.clickCommands;
  }

  /** Whether the message answers the player's own message or command (see SystemMessages). */
  public boolean isOwnReply() {
    return this.ownReply;
  }

  public void markOwnReply() {
    this.ownReply = true;
  }

  /** Whether the message is part of a team announcement ("x──x INFO x──x" and its text). */
  public boolean isAnnouncement() {
    return this.announcement;
  }

  public void markAnnouncement() {
    this.announcement = true;
  }

  /** Whether the message is (part of) a teleport request, e.g. its [Annehmen] line. */
  public boolean isTeleportRequest() {
    return this.teleportRequest;
  }

  public void markTeleportRequest() {
    this.teleportRequest = true;
  }

  /** Whether the message is about player heads (/skull, see SkullMessages). */
  public boolean isSkull() {
    return this.skull;
  }

  public void markSkull() {
    this.skull = true;
  }

  public long timestamp() {
    return this.timestamp;
  }

  public Component displayComponent(boolean withTimestamp) {
    return withTimestamp ? this.timestampedComponent : this.component;
  }

  /**
   * Returns the cached wrapped lines if they were computed for exactly these parameters.
   */
  public List<Component> getWrappedLines(float width, boolean withTimestamp, int textRevision) {
    if (this.wrappedLines == null
        || this.wrappedWidth != width
        || this.wrappedWithTimestamp != withTimestamp
        || this.wrappedTextRevision != textRevision) {
      return null;
    }
    return this.wrappedLines;
  }

  public void setWrappedLines(
      List<Component> lines,
      float width,
      boolean withTimestamp,
      int textRevision
  ) {
    this.wrappedLines = lines;
    this.wrappedWidth = width;
    this.wrappedWithTimestamp = withTimestamp;
    this.wrappedTextRevision = textRevision;
  }
}
