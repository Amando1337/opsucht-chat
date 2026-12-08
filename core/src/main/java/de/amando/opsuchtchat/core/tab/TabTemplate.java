package de.amando.opsuchtchat.core.tab;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Predefined filters for chat tabs. All patterns run against the match text of a message (see
 * {@code ChatText#matchText}: no foreign time prefix, no leading whitespace) and are compiled
 * exactly once.
 *
 * <p>Patterns are compiled with {@link Pattern#MULTILINE}, so {@code ^} also matches at the start
 * of every line: some server messages put the prefix on its own line ("OPSUCHT &raquo;\n...") or
 * consist of several lines. Player names may contain "~" (nicknames).</p>
 *
 * <p>The patterns contain "&raquo;" and "&uuml;"; the sources are compiled as UTF-8 (the default
 * of Java 18 and newer).</p>
 *
 * <p>Pure Java without LabyMod dependencies, so the filter check in the test sources can use it.</p>
 */
public enum TabTemplate {

  /**
   * Every message.
   */
  ALL(null, null, 0xA855F7),

  /**
   * Everything that no other visible tab shows (if "hide messages of other tabs in the main tab" is
   * on, otherwise like {@link #ALL}). The default main tab "OPSUCHT" uses this template.
   */
  REST(null, null, 0xA855F7),

  /**
   * Server messages: "OPSUCHT &raquo; ...".
   */
  SYSTEM("^OPSUCHT\\s*[»>]|" + Patterns.SERVER_PRIVATE_MESSAGE, null, 0xF59E0B),

  /**
   * Private messages: "FREUNDE &raquo; [drachenluck -> Mir] text" and "FREUNDE &raquo; [Du -> Name]
   * text".
   */
  MSG(Patterns.PRIVATE_MESSAGE, Patterns.SERVER_PRIVATE_MESSAGE, 0x22D3EE, "/msg "),

  /**
   * Friend notifications without private messages: "FREUNDE &raquo; drachenluck spielt nun auf
   * cb1!".
   */
  FRIENDS("^FREUNDE\\s*[»>]", Patterns.PRIVATE_MESSAGE, 0x3B82F6),

  /**
   * Clan chat: "@CLAN | (cb5) Co-Anf&uuml;hrer Johnnyboy13372 &raquo; Hallo".
   */
  CLAN(Patterns.CLAN_CHAT, null, 0x22C55E, "@clan "),

  /**
   * Auction house: bids, outbids and sales announced by the server.
   */
  AUCTION(
      "^OPSUCHT\\s*[»>][\\s\\S]*(Gebot|geboten|überboten|Auktion|versteigert)",
      null,
      0xEAB308
  ),

  /**
   * Public player chat: "Rang | Name &raquo; text" (also "Rang | ~Nick &raquo; text"), without clan
   * chat.
   */
  PLAYER(
      "^[^|»\\n]{1,32}\\|\\s*[\\w.~]+\\s*[»>]",
      Patterns.CLAN_CHAT,
      0xE5E7EB
  ),

  /**
   * Empty filter; only the tab's own include pattern decides.
   */
  CUSTOM(null, null, 0x9CA3AF);

  private final Pattern include;
  private final Pattern exclude;
  private final int defaultColor;
  private final String translationKey;
  private final String defaultSendPrefix;

  TabTemplate(String include, String exclude, int defaultColor) {
    this(include, exclude, defaultColor, "");
  }

  TabTemplate(String include, String exclude, int defaultColor, String defaultSendPrefix) {
    this.defaultSendPrefix = defaultSendPrefix;
    this.include = include == null ? null : Pattern.compile(include, Pattern.MULTILINE);
    this.exclude = exclude == null ? null : Pattern.compile(exclude, Pattern.MULTILINE);
    this.defaultColor = defaultColor;
    this.translationKey = "opsuchtchat.template." + this.name().toLowerCase(Locale.ROOT);
  }

  /**
   * Whether the template itself accepts the message. {@link #ALL} and {@link #REST} accept
   * everything here (the tab manager narrows {@link #REST} down), {@link #CUSTOM} accepts nothing
   * on its own.
   *
   * @param matchText the match text of the message
   * @return whether the message belongs to this template
   */
  public boolean matches(String matchText) {
    if (this == ALL || this == REST) {
      return true;
    }

    if (this.include == null || !this.include.matcher(matchText).find()) {
      return false;
    }

    return this.exclude == null || !this.exclude.matcher(matchText).find();
  }

  /**
   * Whether tabs with this template show a selection of messages. Messages such a tab shows are
   * hidden from {@link #REST} tabs.
   *
   * @return false for {@link #ALL} and {@link #REST}
   */
  public boolean isSelective() {
    return this != ALL && this != REST;
  }

  public int getDefaultColor() {
    return this.defaultColor;
  }

  /**
   * The send prefix new tabs with this template get: "@clan " for the clan chat, "/msg " for
   * private messages, empty otherwise.
   */
  public String getDefaultSendPrefix() {
    return this.defaultSendPrefix;
  }

  public String getTranslationKey() {
    return this.translationKey;
  }

  private static final class Patterns {

    private static final String PRIVATE_MESSAGE =
        "^FREUNDE\\s*[»>]\\s*\\[[^\\]\\n]*->[^\\]\\n]*\\]";
    private static final String CLAN_CHAT = "^@CLAN\\s*\\|";
    // Server adverts shaped like a private message: "FREUNDE » [OPSUCHT -> Mir] Psst...".
    private static final String SERVER_PRIVATE_MESSAGE =
        "^FREUNDE\\s*[»>]\\s*\\[\\s*(?i:OPSUCHT|Server|System)\\s*->"
            + "|^FREUNDE\\s*[»>]\\s*\\[[^\\]\\n]*->\\s*(?i:OPSUCHT|Server|System)\\s*\\]";
  }
}
