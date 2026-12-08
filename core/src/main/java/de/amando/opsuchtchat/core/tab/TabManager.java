package de.amando.opsuchtchat.core.tab;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.OpsuchtChatConfig;
import de.amando.opsuchtchat.core.chat.ChatEntry;
import de.amando.opsuchtchat.core.chat.ChatText;
import de.amando.opsuchtchat.core.chat.MessageBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.labymod.api.configuration.exception.ConfigurationSaveException;
import net.labymod.api.util.I18n;

/**
 * Keeps the runtime tabs in step with the persisted tab list, distributes messages and handles all
 * tab actions (add, move, remove, reset). Every message is also kept in a global history, so a tab
 * that is added or whose filter changes is refilled immediately.
 */
public final class TabManager {

  private final OpsuchtChatAddon addon;
  private final MessageBuffer history;

  private final List<ChatTab> tabs = new ArrayList<>();
  private final List<ChatTab> visibleTabs = new ArrayList<>();
  private final Map<TabConfig, ChatTab> stateByConfig = new IdentityHashMap<>();

  private static final String DEFAULT_MAIN_TAB_NAME = "OPSUCHT";
  public static final String LAST_PLACEHOLDER = "{last}";
  private static final String OLD_MSG_PREFIX = "/msg {last} ";

  private final List<ChatTab> previousVisibleTabs = new ArrayList<>();
  private boolean lastRestHides;
  private int lastServerState = 63;

  private ChatTab activeTab;
  private int capacity;
  private String lastPrivatePartner;
  private long lastSentMillis;
  private long lastAnnouncementFrame;
  private long lastPassTaskDone;
  private long lastTeleportRequest;
  private String skullTarget;
  private long skullSentAt;
  private boolean skullAnswered;
  private boolean skullPending;
  private String teleportTarget;
  private long teleportSentAt;
  private boolean teleportAnswered;
  private boolean teleportPending;
  private final RealNames realNames = new RealNames();

  // Player names seen in the chat, newest last, for the tab completion.
  private static final int MAX_KNOWN_NAMES = 500;
  private final Set<String> knownNames = new LinkedHashSet<>();
  private final List<String> foundNames = new ArrayList<>();

  public TabManager(OpsuchtChatAddon addon) {
    this.addon = addon;
    this.capacity = this.config().maxMessages().get();
    this.history = new MessageBuffer(this.capacity);
  }

  private OpsuchtChatConfig config() {
    return this.addon.configuration();
  }

  /**
   * Creates the default tabs if the list is empty (first start or every tab deleted in settings).
   */
  public void ensureDefaults() {
    List<TabConfig> configs = this.config().tabs().get();
    if (!configs.isEmpty()) {
      return;
    }
    this.addDefaultTabs(configs);
    this.save();
  }

  /**
   * One-time switch of the old default main tab to the {@link TabTemplate#REST} template: a tab
   * that still has exactly the old defaults (name "OPSUCHT", template "All", default colour) becomes
   * a "Rest" tab, so private and clan messages only show in their own tabs. Tabs the player changed
   * are left alone. Called once when the addon is enabled.
   */
  public void migrateDefaultMainTab() {
    boolean changed = false;
    for (TabConfig tabConfig : this.config().tabs().get()) {
      if (isOldDefaultMainTab(tabConfig.name().get(), tabConfig.template().get(),
          tabConfig.color().get())) {
        tabConfig.template().set(TabTemplate.REST);
        changed = true;
      }
    }
    if (changed) {
      this.save();
    }
  }

  /**
   * Whether a tab still has the old defaults of the main tab. The colour is compared without its
   * alpha part: LabyMod's colour picker stores the colour with full alpha (0xFFA855F7), the old
   * default was saved without (0xA855F7).
   */
  public static boolean isOldDefaultMainTab(String name, TabTemplate template, Integer color) {
    return DEFAULT_MAIN_TAB_NAME.equals(name)
        && template == TabTemplate.ALL
        && color != null
        && (color & 0xFFFFFF) == (TabTemplate.ALL.getDefaultColor() & 0xFFFFFF);
  }

  /**
   * One-time update for tabs made before send prefixes existed: clan and MSG tabs with an empty
   * prefix get the default ("@clan ", "/msg {last} "). A prefix the player entered is kept.
   */
  public void migrateSendPrefixes() {
    OpsuchtChatConfig config = this.config();
    if (config.sendPrefixDefaultsApplied().get()) {
      return;
    }
    for (TabConfig tabConfig : config.tabs().get()) {
      String prefix = tabConfig.sendPrefix().get();
      TabTemplate template = tabConfig.template().get();
      if ((prefix == null || prefix.isEmpty()) && template != null) {
        tabConfig.sendPrefix().set(template.getDefaultSendPrefix());
      }
    }
    config.sendPrefixDefaultsApplied().set(true);
    this.save();
  }

  /**
   * The MSG default was "/msg {last} " (always the last partner); now it is "/msg " and the player
   * types "Name message". Changes the old default once; a prefix the player wrote stays.
   */
  public void migrateMsgPrefix() {
    OpsuchtChatConfig config = this.config();
    if (config.msgPrefixWithoutLast().get()) {
      return;
    }
    for (TabConfig tabConfig : config.tabs().get()) {
      if (OLD_MSG_PREFIX.equals(tabConfig.sendPrefix().get())) {
        tabConfig.sendPrefix().set(TabTemplate.MSG.getDefaultSendPrefix());
      }
    }
    config.msgPrefixWithoutLast().set(true);
    this.save();
  }

  private void addDefaultTabs(List<TabConfig> configs) {
    configs.add(new TabConfig(DEFAULT_MAIN_TAB_NAME, TabTemplate.REST, 0xA855F7));
    configs.add(new TabConfig("MSG", TabTemplate.MSG, 0x22D3EE));
    configs.add(new TabConfig("CLAN", TabTemplate.CLAN, 0x22C55E));
  }

  /**
   * Brings the runtime tabs in line with the config. Cheap when nothing changed; called every tick
   * and after every own change.
   */
  public void sync() {
    int newCapacity = this.config().maxMessages().get();
    if (newCapacity != this.capacity) {
      this.capacity = newCapacity;
      this.history.resize(newCapacity);
      for (ChatTab tab : this.tabs) {
        tab.messages().resize(newCapacity);
      }
    }

    List<TabConfig> configs = this.config().tabs().get();
    boolean structureChanged = configs.size() != this.tabs.size();
    if (!structureChanged) {
      for (int i = 0; i < configs.size(); i++) {
        if (this.tabs.get(i).config() != configs.get(i)) {
          structureChanged = true;
          break;
        }
      }
    }

    if (structureChanged) {
      Map<TabConfig, ChatTab> previous = new IdentityHashMap<>(this.stateByConfig);
      this.tabs.clear();
      this.stateByConfig.clear();
      for (TabConfig tabConfig : configs) {
        ChatTab tab = previous.get(tabConfig);
        if (tab == null) {
          tab = new ChatTab(tabConfig, this.capacity);
        }
        this.tabs.add(tab);
        this.stateByConfig.put(tabConfig, tab);
      }
    }

    // Server or money messages switched on or off: every tab shows a different selection.
    int serverState = (this.config().showSystemMessages().get() ? 1 : 0)
        + (this.config().showMoneyMessages().get() ? 2 : 0)
        + (this.config().showFriendRequests().get() ? 4 : 0)
        + (this.config().showTeleportRequests().get() ? 8 : 0)
        + (this.config().showAnnouncements().get() ? 16 : 0)
        + (this.config().showSkullMessages().get() ? 32 : 0);
    if (serverState != this.lastServerState) {
      this.lastServerState = serverState;
      for (ChatTab tab : this.tabs) {
        if (!tab.isRest()) {
          this.refill(tab);
        }
      }
      structureChanged = true;
    }

    boolean anyFilterChanged = false;
    for (ChatTab tab : this.tabs) {
      if (tab.updateFilter()) {
        anyFilterChanged = true;
        if (!tab.isRest()) {
          this.refill(tab);
        }
      }
    }

    this.visibleTabs.clear();
    for (ChatTab tab : this.tabs) {
      if (tab.isVisible()) {
        this.visibleTabs.add(tab);
      }
    }

    // What a "Rest" tab shows depends on every other visible tab, so it is refilled whenever any
    // tab, filter, visibility or the setting itself changed.
    boolean restHides = this.config().restHidesOtherTabs().get();
    boolean visibilityChanged = !this.visibleTabs.equals(this.previousVisibleTabs);
    if (structureChanged || anyFilterChanged || visibilityChanged
        || restHides != this.lastRestHides) {
      this.lastRestHides = restHides;
      this.previousVisibleTabs.clear();
      this.previousVisibleTabs.addAll(this.visibleTabs);
      for (ChatTab tab : this.tabs) {
        if (tab.isRest()) {
          this.refill(tab);
        }
      }
    }

    if (this.activeTab == null || !this.visibleTabs.contains(this.activeTab)) {
      this.activeTab = this.visibleTabs.isEmpty() ? null : this.visibleTabs.get(0);
    }
  }

  private void refill(ChatTab tab) {
    MessageBuffer messages = tab.messages();
    messages.clear();
    for (int i = this.history.size() - 1; i >= 0; i--) {
      ChatEntry entry = this.history.getNewest(i);
      if (entry != null && this.shows(tab, entry)) {
        messages.add(entry);
      }
    }
    tab.setScrollOffset(0);
  }

  /**
   * Whether the tab shows the message: its own filter accepts it and, for a "Rest" tab with the
   * setting on, no other visible selective tab shows it.
   */
  private boolean shows(ChatTab tab, ChatEntry entry) {
    if (!tab.accepts(entry)) {
      return false;
    }
    // Team announcements (e.g. a server restart) follow their own switch: on shows the whole
    // announcement in the main tab even with server messages off, off hides it everywhere.
    if (entry.isAnnouncement()) {
      if (!this.config().showAnnouncements().get()) {
        return false;
      }
      if (tab.isRest()) {
        return true;
      }
    }
    // Head messages (/skull) follow their own switch.
    if (entry.isSkull()) {
      if (!this.config().showSkullMessages().get()) {
        return false;
      }
      if (tab.isRest()) {
        return true;
      }
    }
    // The server's note about a finished pass task stays in the main tab with pass tasks on.
    if (tab.isRest() && this.config().passTasks().get()
        && SystemMessages.isPassTaskDone(entry.matchText())) {
      return true;
    }
    // Friend requests follow their own switch: off hides them everywhere, on keeps them in the
    // main tab even if a friends tab shows them too.
    if (SystemMessages.isFriendRequest(entry.matchText())) {
      if (!this.config().showFriendRequests().get()) {
        return false;
      }
      if (tab.isRest()) {
        return true;
      }
    }
    // Teleport requests likewise, with their own switch.
    if (entry.isTeleportRequest()) {
      if (!this.config().showTeleportRequests().get()) {
        return false;
      }
      if (tab.isRest()) {
        return true;
      }
    }
    boolean showMoney = this.config().showMoneyMessages().get();
    if (SystemMessages.hides(this.config().showSystemMessages().get(), showMoney,
        tab.template(), entry.matchText(), entry.isOwnReply())) {
      return false;
    }
    // Money messages (e.g. /sell) always stay in the main tab, even if another tab shows them.
    if (!tab.isRest() || !this.config().restHidesOtherTabs().get()
        || showMoney && SystemMessages.isMoneyMessage(entry.matchText())) {
      return true;
    }
    for (ChatTab other : this.visibleTabs) {
      if (other != tab && other.isSelective() && other.accepts(entry)) {
        return false;
      }
    }
    return true;
  }

  private boolean hasVisibleTab(TabTemplate template) {
    for (ChatTab tab : this.visibleTabs) {
      if (tab.template() == template) {
        return true;
      }
    }
    return false;
  }

  private void rememberPlayerNames(String matchText) {
    this.foundNames.clear();
    ChatText.collectPlayerNames(matchText, this.foundNames);
    for (String name : this.foundNames) {
      this.rememberPlayerName(name);
    }
  }

  /**
   * Remembers a player name for the tab completion; the oldest names are forgotten first.
   */
  public void rememberPlayerName(String name) {
    if (!ChatText.isPlayerName(name)) {
      return;
    }
    this.knownNames.remove(name);
    this.knownNames.add(name);
    if (this.knownNames.size() > MAX_KNOWN_NAMES) {
      Iterator<String> oldest = this.knownNames.iterator();
      oldest.next();
      oldest.remove();
    }
  }

  /**
   * Player names seen in the chat (senders, friends, private messages), for the tab completion.
   */
  public Collection<String> knownPlayerNames() {
    return this.knownNames;
  }

  /**
   * Forgets every message, in the history and in every tab, like the normal chat does when it is
   * cleared. Unread counters and scroll positions start over.
   */
  public void clearMessages() {
    this.history.clear();
    for (ChatTab tab : this.tabs) {
      tab.messages().clear();
      tab.resetUnread();
      tab.setScrollOffset(0);
    }
  }

  /**
   * Forgets every message received up to {@code time}, like {@link #clearMessages()}; messages
   * that came after it stay.
   *
   * @param time the time of the clear
   */
  public void clearMessagesUpTo(long time) {
    this.history.removeUpTo(time);
    for (ChatTab tab : this.tabs) {
      tab.messages().removeUpTo(time);
      tab.resetUnread();
      tab.setScrollOffset(0);
    }
  }

  /**
   * Removes one message (deleted by the server or the game) from the history and every tab.
   */
  public void removeMessage(ChatEntry entry) {
    this.history.remove(entry);
    for (ChatTab tab : this.tabs) {
      if (tab.messages().remove(entry)) {
        tab.setScrollOffset(tab.scrollOffset());
      }
    }
  }

  /**
   * Notes that the player sent a message or command; server messages right after it are its
   * answer and stay visible even with server messages switched off.
   */
  public void messageSent() {
    this.lastSentMillis = System.currentTimeMillis();
  }

  /**
   * A message or command the player sent: also notes a real-name question ("/realname ~Nick").
   */
  public void messageSent(String message) {
    this.messageSent();
    String skull = SkullMessages.target(message);
    if (skull != null) {
      this.skullTarget = skull;
      this.skullSentAt = this.lastSentMillis;
      this.skullAnswered = false;
      this.skullPending = true;
    }
    String teleport = TeleportSent.target(message);
    if (teleport != null) {
      this.teleportTarget = teleport;
      this.teleportSentAt = this.lastSentMillis;
      this.teleportAnswered = false;
      this.teleportPending = true;
    }
    String nick = RealNames.askedNick(message);
    if (nick != null) {
      this.realNames.expect(nick, this.lastSentMillis);
    }
  }

  /**
   * The player whose head the player's own /skull asked for ("" for the own head), if it was
   * sent within {@link SkullMessages#ANSWER_MILLIS} and the server did not answer about the
   * head yet; otherwise {@code null}. Taken only once.
   *
   * @param now the current time
   */
  public String takeUnansweredSkull(long now) {
    if (!this.skullPending || this.skullAnswered
        || now - this.skullSentAt > SkullMessages.ANSWER_MILLIS) {
      return null;
    }
    this.skullPending = false;
    return this.skullTarget;
  }

  /**
   * The player the player's own /tpa went to, once {@link TeleportSent#LOCAL_NOTE_MILLIS} have
   * passed without an answer of the server; otherwise {@code null}. Taken only once.
   *
   * @param now the current time
   */
  public String takeUnansweredTeleport(long now) {
    if (!this.teleportPending || now - this.teleportSentAt < TeleportSent.LOCAL_NOTE_MILLIS) {
      return null;
    }
    this.teleportPending = false;
    return this.teleportAnswered ? null : this.teleportTarget;
  }

  /** When the server last said a pass task is done, 0 if never. */
  public long lastPassTaskDone() {
    return this.lastPassTaskDone;
  }

  /** Real names of nicked players learned in this server visit. */
  public RealNames realNames() {
    return this.realNames;
  }

  public void addMessage(ChatEntry entry) {
    long now = System.currentTimeMillis();
    // Team announcements: the frame line ("x──x INFO x──x") and the lines right after it.
    if (SystemMessages.isAnnouncementFrame(entry.matchText())) {
      this.lastAnnouncementFrame = now;
      entry.markAnnouncement();
    } else if (this.lastAnnouncementFrame > 0L
        && now - this.lastAnnouncementFrame <= SystemMessages.ANNOUNCEMENT_MILLIS) {
      entry.markAnnouncement();
    }
    // Teleport requests: the request and its button lines right after it.
    if (SystemMessages.isTeleportRequest(entry.matchText(), entry.clickCommands())) {
      this.lastTeleportRequest = now;
      entry.markTeleportRequest();
    } else if (this.lastTeleportRequest > 0L
        && now - this.lastTeleportRequest <= SystemMessages.TELEPORT_FOLLOW_MILLIS
        && SystemMessages.isServerLine(entry.matchText())) {
      entry.markTeleportRequest();
    }
    // Head messages: the server's answers to the own /skull and messages about heads.
    if (SkullMessages.isAnswer(entry.matchText(), now, this.skullSentAt, this.skullTarget)) {
      entry.markSkull();
      entry.markOwnReply();
      this.skullAnswered = true;
    } else if (SkullMessages.isHeadMessage(entry.matchText())) {
      entry.markSkull();
    }
    // The server's answer to the player's own /tpa follows the TPA switch.
    if (TeleportSent.isAnswer(entry.matchText(), now, this.teleportSentAt, this.teleportTarget)) {
      entry.markTeleportRequest();
      entry.markOwnReply();
      this.teleportAnswered = true;
    }
    if (SystemMessages.isPassTaskDone(entry.matchText())) {
      this.lastPassTaskDone = now;
    }
    boolean realNameAnswer = this.realNames.learn(entry.matchText(), now) != null;
    if (realNameAnswer || SystemMessages.isOwnReply(now, this.lastSentMillis)) {
      // The answer to the player's own real-name click stays visible like any own reply.
      entry.markOwnReply();
    }
    this.history.add(entry);
    String partner = ChatText.privateMessagePartner(entry.matchText());
    if (partner != null) {
      this.setLastPrivatePartner(partner);
    }
    this.rememberPlayerNames(entry.matchText());
    boolean unreadEnabled = this.config().unreadIndicator().get();
    for (ChatTab tab : this.tabs) {
      if (!this.shows(tab, entry)) {
        continue;
      }

      tab.messages().add(entry);
      if (tab == this.activeTab) {
        if (tab.scrollOffset() > 0) {
          // Keep the view stable while the user reads older messages.
          tab.setScrollOffset(tab.scrollOffset() + 1);
        }
      } else if (unreadEnabled && tab.isVisible()) {
        tab.incrementUnread();
      }
    }
  }

  /**
   * The last other player of a private message ("[Name -> Mir]" or "[Du -> Name]"), for the
   * "{last}" placeholder of a send prefix.
   *
   * @return the name, or {@code null} if there was no private message yet
   */
  public String lastPrivatePartner() {
    if (this.lastPrivatePartner == null) {
      String stored = this.config().lastPrivatePartner().get();
      this.lastPrivatePartner = stored == null || stored.isBlank() ? null : stored;
    }
    return this.lastPrivatePartner;
  }

  /**
   * The text to put in front of a message sent from the tab, with "{last}" filled in. Commands
   * ("/...") and messages that already start with the prefix (case ignored, e.g. "@clan hi") get
   * none.
   *
   * @param tab  the tab the message is sent from, may be {@code null}
   * @param text the typed message
   * @return the prefix, an empty string if none is added, or {@code null} if it needs "{last}" and
   *     no private message was received yet
   */
  public String resolveSendPrefix(ChatTab tab, String text) {
    if (tab == null || text.startsWith("/")) {
      return "";
    }
    String prefix = tab.config().sendPrefix().get();
    if (prefix == null || prefix.isEmpty()) {
      return "";
    }
    int placeholder = prefix.indexOf(LAST_PLACEHOLDER);
    String head = (placeholder < 0 ? prefix : prefix.substring(0, placeholder)).strip();
    if (!head.isEmpty()
        && text.toLowerCase(Locale.ROOT).startsWith(head.toLowerCase(Locale.ROOT))) {
      return "";
    }
    return ChatText.fillPlaceholder(prefix, LAST_PLACEHOLDER, this.lastPrivatePartner());
  }

  /**
   * Whether the player has to type the name in front of the message, because the tab's prefix is
   * a private message command without a player, like "/msg " ("/msg " + "Name text").
   *
   * @param tab  the active tab
   * @param text the typed text
   * @return true if the text must start with a player name
   */
  public boolean needsPlayerName(ChatTab tab, String text) {
    return ChatText.isPrivateMessageCommandWithoutName(this.resolveSendPrefix(tab, text));
  }

  /**
   * Remembers the player for "{last}", also across restarts: set by private messages, by a sent
   * "/msg Name ..." and by a click on a private message.
   *
   * @param name the player name
   */
  public void setLastPrivatePartner(String name) {
    if (name == null || name.isBlank()) {
      return;
    }
    this.lastPrivatePartner = name;
    this.config().lastPrivatePartner().set(name);
  }

  public List<ChatTab> visibleTabs() {
    return this.visibleTabs;
  }

  public ChatTab activeTab() {
    return this.activeTab;
  }

  public void setActiveTab(ChatTab tab) {
    this.activeTab = tab;
    if (tab != null) {
      tab.resetUnread();
      tab.setScrollOffset(0);
    }
  }

  public void addTab(TabTemplate template) {
    TabConfig tabConfig = new TabConfig(
        I18n.translate(template.getTranslationKey()),
        template,
        template.getDefaultColor()
    );
    this.config().tabs().get().add(tabConfig);
    this.save();
    this.sync();
    this.setActiveTab(this.stateByConfig.get(tabConfig));
  }

  /**
   * Moves a tab one position within the visible tabs.
   *
   * @param direction -1 = left, 1 = right
   */
  public void moveTab(ChatTab tab, int direction) {
    int visibleIndex = this.visibleTabs.indexOf(tab);
    int targetVisibleIndex = visibleIndex + direction;
    if (visibleIndex < 0 || targetVisibleIndex < 0
        || targetVisibleIndex >= this.visibleTabs.size()) {
      return;
    }

    List<TabConfig> configs = this.config().tabs().get();
    int from = configs.indexOf(tab.config());
    int to = configs.indexOf(this.visibleTabs.get(targetVisibleIndex).config());
    if (from < 0 || to < 0) {
      return;
    }

    TabConfig other = configs.get(to);
    configs.set(to, tab.config());
    configs.set(from, other);
    this.save();
    this.sync();
  }

  public boolean canRemove() {
    return this.tabs.size() > 1;
  }

  public void removeTab(ChatTab tab) {
    if (!this.canRemove()) {
      return;
    }
    this.config().tabs().get().remove(tab.config());
    this.save();
    this.sync();
  }

  public void resetToDefaults() {
    List<TabConfig> configs = this.config().tabs().get();
    configs.clear();
    this.addDefaultTabs(configs);
    this.save();
    this.sync();
  }

  private void save() {
    try {
      this.addon.saveConfiguration();
    } catch (ConfigurationSaveException exception) {
      this.addon.logger().error("Could not save the OPSUCHT Chat tabs", exception);
    }
  }
}
