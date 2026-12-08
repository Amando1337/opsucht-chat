package de.amando.opsuchtchat.core.listener;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.chat.ChatClearDetector;
import de.amando.opsuchtchat.core.chat.ChatComponents;
import de.amando.opsuchtchat.core.chat.ChatEntry;
import de.amando.opsuchtchat.core.chat.ChatText;
import de.amando.opsuchtchat.core.chat.ServerChangeGuard;
import java.util.Objects;
import java.util.UUID;
import net.labymod.api.client.chat.ChatMessage;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.serializer.plain.PlainTextComponentSerializer;
import net.labymod.api.event.Phase;
import net.labymod.api.event.Priority;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.chat.ChatClearEvent;
import net.labymod.api.event.client.resources.pack.ResourceReloadEvent;
import net.labymod.api.event.client.chat.ChatMessageAddEvent;
import net.labymod.api.event.client.chat.ChatMessageUpdateEvent;
import net.labymod.api.event.client.chat.ChatReceiveEvent;
import net.labymod.api.event.client.chat.advanced.AdvancedChatTabMessageEvent;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.labymod.api.event.client.network.server.ServerDisconnectEvent;
import net.labymod.api.event.client.network.server.ServerJoinEvent;
import net.labymod.api.event.client.network.server.ServerSwitchEvent;
import net.labymod.api.event.client.network.server.SubServerSwitchEvent;
import net.labymod.api.event.client.world.WorldEnterEvent;
import net.labymod.api.event.client.world.WorldLeaveEvent;

/**
 * Captures chat messages for the tab chat and keeps them out of the normal chat.
 *
 * <p>Server messages arrive through {@link ChatReceiveEvent}; this listener runs last so other
 * addons can edit or cancel first. Messages that only reach the chat history (for example client
 * messages such as "screenshot saved", or messages another addon re-adds) are picked up from
 * {@link ChatMessageAddEvent}. The most recently captured messages are remembered so nothing is
 * stored twice.</p>
 *
 * <p>The addon stores the <em>original</em> component of a message, without changes other addons
 * or LabyMod made later, and removes a foreign time prefix ("00:43:36 ...") so only the addon's own
 * {@code [HH:mm]} is shown and the tab filters see the real start of the message.</p>
 *
 * <p>Hiding the normal chat: LabyMod shows the chat through its chat tabs, and every message that
 * goes into one of them fires {@link AdvancedChatTabMessageEvent}. Cancelling that event keeps the
 * message out of LabyMod's chat, including messages {@link ChatMessageAddEvent} cannot cancel.</p>
 *
 * <p>Only reads messages. Nothing is ever sent to the server.</p>
 */
public class ChatListener {

  private static final int RECENT_SIZE = 128;

  private final OpsuchtChatAddon addon;
  private final ChatMessage[] recentMessages = new ChatMessage[RECENT_SIZE];
  private final UUID[] recentIds = new UUID[RECENT_SIZE];
  private final ChatEntry[] recentEntries = new ChatEntry[RECENT_SIZE];
  private final ChatClearDetector clearDetector = new ChatClearDetector();
  private final ServerChangeGuard serverChangeGuard = new ServerChangeGuard();
  private int recentIndex;

  public ChatListener(OpsuchtChatAddon addon) {
    this.addon = addon;
  }

  @Subscribe(Priority.LATEST)
  public void onChatReceive(ChatReceiveEvent event) {
    if (event.isCancelled() || !this.addon.isActive()) {
      return;
    }

    ChatMessage message = event.chatMessage();
    if (!this.wasCaptured(message)) {
      this.capture(message);
    }

    if (this.hidesNormalChat()) {
      event.setCancelled(true);
    }
  }

  @Subscribe(Priority.LATEST)
  public void onChatMessageAdd(ChatMessageAddEvent event) {
    if (!event.justReceived() || !this.addon.isActive()) {
      return;
    }

    ChatMessage message = event.chatMessage();
    if (this.wasCaptured(message)) {
      return;
    }
    this.capture(message);
  }

  @Subscribe(Priority.LATEST)
  public void onChatTabMessage(AdvancedChatTabMessageEvent event) {
    if (this.addon.isActive() && this.hidesNormalChat()) {
      event.setCancelled(true);
    }
  }

  private boolean hidesNormalChat() {
    return this.addon.configuration().hideVanillaChat().get();
  }

  /**
   * The normal chat was cleared (by the game, a mod or a command): the tab chat forgets everything
   * as well. Always on: old messages must not stay readable after a clear.
   */
  @Subscribe(Priority.LATEST)
  public void onChatClear(ChatClearEvent event) {
    if (!event.isCancelled()) {
      // Carried out a moment later, unless a server change caused it (see ServerChangeGuard).
      this.serverChangeGuard.clearRequested(System.currentTimeMillis());
      if (this.addon.configuration().debugLog().get()) {
        this.addon.logger().info("Game chat clear requested");
      }
    }
  }

  @Subscribe
  public void onGameTick(GameTickEvent event) {
    if (event.phase() != Phase.POST) {
      return;
    }
    long clearUpTo = this.serverChangeGuard.dueClear(System.currentTimeMillis());
    if (clearUpTo > 0L) {
      this.addon.tabManager().clearMessagesUpTo(clearUpTo);
      if (this.addon.configuration().debugLog().get()) {
        this.addon.logger().info("Game chat clear carried out (no server change near it)");
      }
    }
  }

  // Changing the server or world: the game's chat clear and the server's empty lines that come
  // with it do not clear the tab chat.

  @Subscribe
  public void onServerJoin(ServerJoinEvent event) {
    this.serverChangeGuard.serverChanged(System.currentTimeMillis());
  }

  @Subscribe
  public void onServerSwitch(ServerSwitchEvent event) {
    this.serverChangeGuard.serverChanged(System.currentTimeMillis());
  }

  @Subscribe
  public void onSubServerSwitch(SubServerSwitchEvent event) {
    this.serverChangeGuard.serverChanged(System.currentTimeMillis());
  }

  @Subscribe
  public void onDisconnect(ServerDisconnectEvent event) {
    this.serverChangeGuard.serverChanged(System.currentTimeMillis());
  }

  @Subscribe
  public void onWorldEnter(WorldEnterEvent event) {
    this.serverChangeGuard.serverChanged(System.currentTimeMillis());
  }

  // A server's resource pack (e.g. on the Farmwelt) freezes the game for a while; the chat clear
  // and empty lines of the server change can come only after it.
  @Subscribe
  public void onResourceReload(ResourceReloadEvent event) {
    this.serverChangeGuard.serverChanged(System.currentTimeMillis());
  }

  @Subscribe
  public void onWorldLeave(WorldLeaveEvent event) {
    this.serverChangeGuard.serverChanged(System.currentTimeMillis());
  }

  /**
   * A received message was deleted (for example by the server, which LabyMod reports as an update
   * without a new text): it goes from the tab chat too.
   */
  @Subscribe(Priority.LATEST)
  public void onChatMessageUpdate(ChatMessageUpdateEvent event) {
    if (event.isCancelled() || event.newComponent() != null) {
      return;
    }
    ChatMessage message = event.message();
    for (int i = 0; i < RECENT_SIZE; i++) {
      if (this.recentMessages[i] == message && this.recentEntries[i] != null) {
        this.addon.tabManager().removeMessage(this.recentEntries[i]);
        this.recentEntries[i] = null;
      }
    }
  }

  private void clearMessages() {
    this.addon.tabManager().clearMessages();
    for (int i = 0; i < RECENT_SIZE; i++) {
      this.recentEntries[i] = null;
    }
  }

  private void capture(ChatMessage message) {
    int slot = this.recentIndex;
    this.recentMessages[slot] = message;
    this.recentIds[slot] = message.messageId();
    this.recentEntries[slot] = null;
    this.recentIndex = (this.recentIndex + 1) % RECENT_SIZE;

    Component component = message.originalComponent();
    String plainText = message.getOriginalPlainText();
    if (component == null) {
      component = message.component();
      plainText = message.getPlainText();
    }
    if (plainText == null) {
      plainText = "";
    }
    if (this.addon.configuration().debugLog().get()) {
      this.addon.logger().info("Chat message: \"" + ChatText.escapeForLog(plainText) + "\"");
    }

    // A team member cleared the chat (many empty lines and/or a notice): forget everything before.
    // Empty lines are never stored.
    // Empty lines on joining a server are no clear; a notice like "Der Chat wurde geleert" is.
    long now = System.currentTimeMillis();
    boolean joining = this.serverChangeGuard.ignoresClear(now, plainText);
    switch (this.clearDetector.check(plainText, now)) {
      case DROP -> {
        return;
      }
      case CLEAR_AND_DROP -> {
        if (!joining) {
          this.clearMessages();
        }
        return;
      }
      case CLEAR_AND_KEEP -> {
        if (!joining) {
          this.clearMessages();
        }
      }
      default -> {
        // Store as usual.
      }
    }

    int prefixLength = ChatText.foreignTimestampLength(plainText);
    if (prefixLength > 0) {
      Component stripped = ChatComponents.removeLeadingCharacters(component, prefixLength);
      if (stripped != component) {
        component = stripped;
        plainText = plainText.substring(prefixLength);
      }
    }

    if (this.addon.configuration().hideEmptyArrowLines().get()) {
      if (ChatText.isOnlyFrameLines(plainText)) {
        // A message that is only a "»" line: nothing to read, it would show as an empty line
        // with just the time.
        return;
      }
      Component untrimmed = component;
      String untrimmedText = plainText;
      // OPSUCHT frames player messages with lines that only contain "»". Drop them, so the
      // timestamp is on the line with the text.
      int suffixStart = ChatText.emptyFrameSuffixStart(plainText);
      int framePrefix = ChatText.emptyFramePrefixLength(plainText);
      if (framePrefix < suffixStart) {
        if (suffixStart < plainText.length()) {
          Component shortened = ChatComponents.keepLeadingCharacters(component, suffixStart);
          if (shortened != component) {
            component = shortened;
            plainText = plainText.substring(0, suffixStart);
          }
        }
        if (framePrefix > 0) {
          Component shortened = ChatComponents.removeLeadingCharacters(component, framePrefix);
          if (shortened != component) {
            component = shortened;
            plainText = plainText.substring(framePrefix);
          }
        }
      }
      if (component != untrimmed && !plainText.equals(
          PlainTextComponentSerializer.plainText().serialize(component))) {
        // The parts of the message did not match its text (another kind of part, for example):
        // better the whole message with its frame lines than a cut one that misses text.
        component = untrimmed;
        plainText = untrimmedText;
      }
    }

    // Own receive time: used for the [HH:mm] prefix and for fading out while the chat is closed.
    ChatEntry entry = new ChatEntry(component, plainText, System.currentTimeMillis());
    this.recentEntries[slot] = entry;
    this.addon.tabManager().addMessage(entry);
    if (entry.isAnnouncement() && this.addon.configuration().debugLog().get()) {
      this.addon.logger().info("  (part of a team announcement)");
    }
  }

  private boolean wasCaptured(ChatMessage message) {
    UUID id = message.messageId();
    for (int i = 0; i < RECENT_SIZE; i++) {
      if (this.recentMessages[i] == message
          || (id != null && Objects.equals(this.recentIds[i], id))) {
        return true;
      }
    }
    return false;
  }
}
