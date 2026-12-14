package de.amando.opsuchtchat.core;

import de.amando.opsuchtchat.core.booster.BoosterTimes;
import de.amando.opsuchtchat.core.command.CommandSuggestionBridge;
import de.amando.opsuchtchat.core.item.ItemHoverBridge;
import de.amando.opsuchtchat.core.editor.HudEditorActivity;
import de.amando.opsuchtchat.core.generated.DefaultReferenceStorage;
import de.amando.opsuchtchat.core.input.ChatInputActivity;
import de.amando.opsuchtchat.core.listener.AdvertReminderListener;
import de.amando.opsuchtchat.core.listener.BoosterListener;
import de.amando.opsuchtchat.core.listener.ChatListener;
import de.amando.opsuchtchat.core.listener.InputListener;
import de.amando.opsuchtchat.core.listener.OwnCommandListener;
import de.amando.opsuchtchat.core.listener.PassTaskListener;
import de.amando.opsuchtchat.core.listener.ScreenListener;
import de.amando.opsuchtchat.core.listener.ServerListener;
import de.amando.opsuchtchat.core.listener.TickListener;
import de.amando.opsuchtchat.core.tab.TabManager;
import de.amando.opsuchtchat.core.widget.BoosterHudWidget;
import de.amando.opsuchtchat.core.widget.ChatHudWidget;
import java.util.Locale;
import net.labymod.api.addon.LabyAddon;
import net.labymod.api.client.gui.hud.HudWidgetRegistry;
import net.labymod.api.client.gui.hud.binding.category.HudWidgetCategory;
import net.labymod.api.client.network.server.ServerAddress;
import net.labymod.api.client.network.server.ServerData;
import net.labymod.api.configuration.exception.ConfigurationSaveException;
import net.labymod.api.models.addon.annotation.AddonMain;

/**
 * OPSUCHT Chat: a tabbed chat for the German Minecraft server OPSUCHT.net.
 *
 * <p>The addon displays and sorts messages and replaces the chat input. It never sends anything on
 * its own: a message or command is only sent when the player presses Enter in the chat input or
 * clicks a command in a message.</p>
 */
@AddonMain
public class OpsuchtChatAddon extends LabyAddon<OpsuchtChatConfig> {

  private static final String OPSUCHT_DOMAIN = "opsucht.net";
  private static final int CHAT_POSITION_VERSION = 1;

  private TabManager tabManager;
  private ChatHudWidget chatWidget;
  private ChatInputActivity chatInput;
  private boolean hudEditorOpen;
  private boolean chatInputFailed;
  private CommandSuggestionBridge commandSuggestionBridge;
  private ItemHoverBridge itemHoverBridge;
  private boolean itemHoverFailed;
  private AdvertReminderListener advertReminder;
  private BoosterTimes boosterTimes;
  private boolean commandSuggestionsFailed;

  private ServerData cachedServerData;
  private boolean cachedOnOpsucht;

  @Override
  protected void enable() {
    this.registerSettingCategory();

    this.tabManager = new TabManager(this);
    this.tabManager.ensureDefaults();
    this.tabManager.migrateDefaultMainTab();
    this.tabManager.migrateSendPrefixes();
    this.tabManager.migrateMsgPrefix();
    this.migrateChatPosition();
    this.migrateClock();
    this.tabManager.sync();
    this.configuration().setResetTabsAction(this.tabManager::resetToDefaults);
    this.configuration().setOpenHudEditorAction(this::openHudEditor);

    HudWidgetRegistry registry = this.labyAPI().hudWidgetRegistry();
    HudWidgetCategory category = new HudWidgetCategory(this, "opsucht_chat");
    registry.categoryRegistry().register(category);

    this.chatWidget = new ChatHudWidget(this, category);
    registry.register(this.chatWidget);

    this.boosterTimes = new BoosterTimes();
    this.boosterTimes.load(this.configuration().boosterState().get(), System.currentTimeMillis());
    registry.register(new BoosterHudWidget(this, category));

    this.registerListener(new ChatListener(this));
    this.registerListener(new InputListener(this));
    this.registerListener(new TickListener(this));
    this.registerListener(new ScreenListener(this));
    this.registerListener(new ServerListener(this));
    this.registerListener(new PassTaskListener(this));
    this.registerListener(new BoosterListener(this));
    this.registerListener(new OwnCommandListener(this));
    this.advertReminder = new AdvertReminderListener(this);
    this.registerListener(this.advertReminder);
  }

  @Override
  protected Class<OpsuchtChatConfig> configurationClass() {
    return OpsuchtChatConfig.class;
  }

  /**
   * Tells the advert reminder that the player sent a message (only an advert restarts it).
   */
  public void messageSent(String message) {
    this.tabManager.messageSent(message);
    if (this.advertReminder != null) {
      this.advertReminder.messageSent(message);
    }
  }

  /** The running boosters, read from the booster menu. */
  public BoosterTimes boosterTimes() {
    return this.boosterTimes;
  }

  public TabManager tabManager() {
    return this.tabManager;
  }

  public ChatHudWidget chatWidget() {
    return this.chatWidget;
  }

  /**
   * The addon's own chat input, if it is open right now.
   *
   * @return the open chat input or {@code null}
   */
  public ChatInputActivity chatInput() {
    return this.chatInput;
  }

  public void setChatInput(ChatInputActivity chatInput) {
    this.chatInput = chatInput;
  }

  /**
   * Command suggestions through Minecraft's command tree, from the version-dependent module.
   *
   * @return the bridge, or {@code null} if there is none for this Minecraft version or it failed
   */
  public CommandSuggestionBridge commandSuggestionBridge() {
    if (this.commandSuggestionsFailed) {
      return null;
    }
    if (this.commandSuggestionBridge == null) {
      try {
        DefaultReferenceStorage references = this.referenceStorageAccessor();
        this.commandSuggestionBridge =
            references == null ? null : references.commandSuggestionBridge();
      } catch (RuntimeException | LinkageError exception) {
        this.disableCommandSuggestions(exception);
      }
    }
    return this.commandSuggestionBridge;
  }

  /**
   * Full items of item hovers in the chat, from the version-dependent module.
   *
   * @return the bridge, or {@code null} if there is none for this Minecraft version or it failed
   */
  public ItemHoverBridge itemHoverBridge() {
    if (this.itemHoverFailed) {
      return null;
    }
    if (this.itemHoverBridge == null) {
      try {
        DefaultReferenceStorage references = this.referenceStorageAccessor();
        this.itemHoverBridge = references == null ? null : references.itemHoverBridge();
      } catch (RuntimeException | LinkageError exception) {
        this.disableItemHover(exception);
      }
    }
    return this.itemHoverBridge;
  }

  /**
   * Turns reading full hover items off until the game is restarted, after an error; item hovers
   * then only show the item type.
   */
  public void disableItemHover(Throwable cause) {
    this.itemHoverFailed = true;
    this.itemHoverBridge = null;
    this.logger().warn("Reading item hovers failed, only showing the item type", cause);
  }

  /**
   * Turns the command suggestions off until the game is restarted, after an error; the chat input
   * then only lists the command names.
   */
  public void disableCommandSuggestions(Throwable cause) {
    this.commandSuggestionsFailed = true;
    this.commandSuggestionBridge = null;
    this.logger().warn("Command suggestions failed, only listing command names", cause);
  }

  /**
   * One-time reset of a chat position stored by an older version, which could take over LabyMod's
   * shifted position. The chat then starts at the default place (bottom left).
   */
  private void migrateChatPosition() {
    OpsuchtChatConfig config = this.configuration();
    if (config.chatPositionVersion().get() >= CHAT_POSITION_VERSION) {
      return;
    }
    config.chatPositionX().set(-1.0F);
    config.chatPositionY().set(-1.0F);
    config.chatPositionVersion().set(CHAT_POSITION_VERSION);
    try {
      this.saveConfiguration();
    } catch (ConfigurationSaveException exception) {
      this.logger().warn("Could not save the OPSUCHT Chat settings", exception);
    }
  }

  /**
   * The clock in the tab bar is off by default now. Switches it off once for installations that
   * still have the old default; the player can switch it on again afterwards.
   */
  private void migrateClock() {
    OpsuchtChatConfig config = this.configuration();
    if (config.clockDefaultApplied().get()) {
      return;
    }
    config.showClock().set(false);
    config.clockDefaultApplied().set(true);
    try {
      this.saveConfiguration();
    } catch (ConfigurationSaveException exception) {
      this.logger().warn("Could not save the OPSUCHT Chat settings", exception);
    }
  }

  /**
   * Opens the addon's HUD editor (gear in the tab bar, key binding, settings button).
   */
  public void openHudEditor() {
    try {
      this.labyAPI().minecraft().minecraftWindow().displayScreen(new HudEditorActivity(this));
    } catch (RuntimeException exception) {
      this.logger().warn("Could not open the OPSUCHT Chat HUD editor", exception);
    }
  }

  /**
   * Whether the own chat input failed to open in this game session. The normal Minecraft chat input
   * is used then until the game is restarted.
   *
   * @return whether the own chat input is switched off because of an error
   */
  public boolean isChatInputFailed() {
    return this.chatInputFailed;
  }

  /**
   * Switches the own chat input off for this game session after an error and logs it.
   *
   * @param cause what went wrong
   */
  public void disableChatInput(Throwable cause) {
    this.chatInputFailed = true;
    this.chatInput = null;
    this.logger().warn(
        "Could not open the OPSUCHT Chat input, using the normal chat input instead", cause);
  }

  public boolean isHudEditorOpen() {
    return this.hudEditorOpen;
  }

  public void setHudEditorOpen(boolean hudEditorOpen) {
    this.hudEditorOpen = hudEditorOpen;
  }

  /**
   * Forgets the chat input if it is still the given one.
   */
  public void clearChatInput(ChatInputActivity chatInput) {
    if (this.chatInput == chatInput) {
      this.chatInput = null;
    }
  }

  /**
   * Whether the addon should currently capture, hide and display messages: it is enabled and,
   * unless "only on OPSUCHT" is switched off, the player is connected to opsucht.net or one of its
   * subdomains.
   *
   * @return whether the tab chat is active
   */
  public boolean isActive() {
    if (!this.configuration().enabled().get()) {
      return false;
    }

    if (!this.configuration().onlyOnOpsucht().get()) {
      return true;
    }

    return this.isOnOpsucht();
  }

  /**
   * Whether the tab chat takes the place of the normal chat and its input: the addon is active and
   * the chat widget is switched on. Without the widget nothing would draw the messages and the
   * input line, so the normal chat stays then.
   *
   * @return whether the normal chat may be hidden and its input replaced
   */
  public boolean replacesNormalChat() {
    return this.isActive()
        && this.chatWidget != null
        && this.chatWidget.getConfig() != null
        && this.chatWidget.isEnabled();
  }

  /**
   * Whether the player is connected to opsucht.net or one of its subdomains.
   */
  public boolean isOnOpsucht() {
    ServerData serverData = this.labyAPI().serverController().getCurrentServerData();
    if (serverData != this.cachedServerData) {
      this.cachedServerData = serverData;
      this.cachedOnOpsucht = isOpsuchtAddress(serverData);
    }
    return this.cachedOnOpsucht;
  }

  private static boolean isOpsuchtAddress(ServerData serverData) {
    if (serverData == null) {
      return false;
    }

    ServerAddress address = serverData.address();
    if (address == null || address.getHost() == null) {
      return false;
    }

    String host = address.getHost().toLowerCase(Locale.ROOT);
    while (host.endsWith(".")) {
      host = host.substring(0, host.length() - 1);
    }
    return host.equals(OPSUCHT_DOMAIN) || host.endsWith("." + OPSUCHT_DOMAIN);
  }
}
