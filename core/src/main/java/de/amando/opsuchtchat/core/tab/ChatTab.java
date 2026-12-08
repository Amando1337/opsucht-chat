package de.amando.opsuchtchat.core.tab;

import de.amando.opsuchtchat.core.chat.ChatEntry;
import de.amando.opsuchtchat.core.chat.MessageBuffer;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.labymod.api.client.component.Component;

/**
 * Runtime state of a tab: its compiled filter, received messages, unread count and scroll position.
 * The persisted part lives in {@link TabConfig}.
 */
public final class ChatTab {

  private final TabConfig config;
  private final MessageBuffer messages;

  private TabTemplate compiledTemplate;
  private String compiledInclude;
  private String compiledExclude;
  private Pattern includePattern;
  private Pattern excludePattern;
  private boolean invalidPattern;

  private int unreadCount;
  private int scrollOffset;

  private String labelName;
  private Component label;
  private String shortLabelName;
  private int shortLabelLength = -1;
  private Component shortLabel;
  private int unreadTextCount = -1;
  private String unreadText;

  public ChatTab(TabConfig config, int capacity) {
    this.config = config;
    this.messages = new MessageBuffer(capacity);
  }

  public TabConfig config() {
    return this.config;
  }

  public MessageBuffer messages() {
    return this.messages;
  }

  /**
   * Recompiles the filter if template or patterns were edited in the settings.
   *
   * @return true if the filter changed and the messages must be refilled
   */
  public boolean updateFilter() {
    TabTemplate template = this.config.template().get();
    String include = nullToEmpty(this.config.includeRegex().get());
    String exclude = nullToEmpty(this.config.excludeRegex().get());
    if (template == this.compiledTemplate
        && Objects.equals(include, this.compiledInclude)
        && Objects.equals(exclude, this.compiledExclude)) {
      return false;
    }

    this.compiledTemplate = template == null ? TabTemplate.ALL : template;
    this.compiledInclude = include;
    this.compiledExclude = exclude;
    this.invalidPattern = false;
    this.includePattern = this.compile(include);
    this.excludePattern = this.compile(exclude);
    return true;
  }

  private Pattern compile(String regex) {
    if (regex.isEmpty()) {
      return null;
    }
    try {
      // Like the templates: ^ also matches at the start of every line of a multi-line message.
      return Pattern.compile(regex, Pattern.MULTILINE);
    } catch (PatternSyntaxException exception) {
      this.invalidPattern = true;
      return null;
    }
  }

  public boolean hasInvalidPattern() {
    return this.invalidPattern;
  }

  /**
   * Whether the tab's template is {@link TabTemplate#REST}.
   */
  /**
   * The template the tab filters with, or {@code null} before the filter is set up.
   */
  public TabTemplate template() {
    return this.compiledTemplate;
  }

  public boolean isRest() {
    return this.compiledTemplate == TabTemplate.REST;
  }

  /**
   * Whether messages this tab shows are hidden from {@link TabTemplate#REST} tabs.
   */
  public boolean isSelective() {
    return this.compiledTemplate != null && this.compiledTemplate.isSelective();
  }

  /**
   * Whether the tab's own filter (template and patterns) accepts the message. For a
   * {@link TabTemplate#REST} tab the tab manager additionally checks the other tabs.
   */
  public boolean accepts(ChatEntry entry) {
    String text = entry.matchText();
    if (this.excludePattern != null && this.excludePattern.matcher(text).find()) {
      return false;
    }

    if (this.compiledTemplate == TabTemplate.CUSTOM) {
      return this.includePattern != null && this.includePattern.matcher(text).find();
    }

    if (!this.compiledTemplate.matches(text)) {
      return false;
    }

    return this.includePattern == null || this.includePattern.matcher(text).find();
  }

  public String name() {
    String name = this.config.name().get();
    return name == null ? "" : name;
  }

  /**
   * The tab label, rebuilt only when the name changes.
   */
  public Component label() {
    String name = this.name();
    if (!name.equals(this.labelName)) {
      this.labelName = name;
      this.label = Component.text(name);
    }
    return this.label;
  }

  /**
   * The tab label cut to the given number of characters with "…" at the end, rebuilt only when
   * name or length change.
   *
   * @param length how many characters of the name to keep
   * @return the shortened label, or the full label if the name is not longer
   */
  public Component shortLabel(int length) {
    String name = this.name();
    if (length >= name.length()) {
      return this.label();
    }
    if (length != this.shortLabelLength || !name.equals(this.shortLabelName)) {
      this.shortLabelLength = length;
      this.shortLabelName = name;
      this.shortLabel = Component.text(name.substring(0, Math.max(0, length)).stripTrailing() + "…");
    }
    return this.shortLabel;
  }

  /**
   * The unread counter as text ("99+" above 99), rebuilt only when the count changes.
   */
  public String unreadText() {
    if (this.unreadTextCount != this.unreadCount) {
      this.unreadTextCount = this.unreadCount;
      this.unreadText = this.unreadCount > 99 ? "99+" : Integer.toString(this.unreadCount);
    }
    return this.unreadText;
  }

  public int color() {
    Integer color = this.config.color().get();
    return 0xFF000000 | (color == null ? 0xFFFFFF : color);
  }

  public boolean isVisible() {
    return Boolean.TRUE.equals(this.config.visible().get());
  }

  public int unreadCount() {
    return this.unreadCount;
  }

  public void incrementUnread() {
    if (this.unreadCount < 999) {
      this.unreadCount++;
    }
  }

  public void resetUnread() {
    this.unreadCount = 0;
  }

  public int scrollOffset() {
    return this.scrollOffset;
  }

  public void setScrollOffset(int scrollOffset) {
    int max = Math.max(0, this.messages.size() - 1);
    this.scrollOffset = Math.max(0, Math.min(max, scrollOffset));
  }

  private static String nullToEmpty(String value) {
    return value == null ? "" : value;
  }
}
