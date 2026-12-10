package de.amando.opsuchtchat.core;

import de.amando.opsuchtchat.core.advert.AdvertSound;
import de.amando.opsuchtchat.core.tab.TabConfig;
import java.util.ArrayList;
import java.util.List;
import net.labymod.api.addon.AddonConfig;
import net.labymod.api.client.gui.screen.key.Key;
import net.labymod.api.client.gui.screen.widget.widgets.input.ButtonWidget.ButtonSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.KeybindWidget.KeyBindSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.dropdown.DropdownWidget.DropdownSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.SliderWidget.SliderSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.SwitchWidget.SwitchSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.TextFieldWidget.TextFieldSetting;
import net.labymod.api.configuration.loader.annotation.ConfigName;
import net.labymod.api.configuration.loader.annotation.Exclude;
import net.labymod.api.configuration.loader.property.ConfigProperty;
import net.labymod.api.configuration.settings.Setting;
import net.labymod.api.configuration.settings.annotation.SettingSection;
import net.labymod.api.util.MethodOrder;

@ConfigName("settings")
public class OpsuchtChatConfig extends AddonConfig {

  @SwitchSetting
  private final ConfigProperty<Boolean> enabled = new ConfigProperty<>(true);

  // Size & appearance
  @SettingSection("appearance")
  @SliderSetting(min = 0, max = 100, steps = 1)
  private final ConfigProperty<Integer> backgroundOpacity = new ConfigProperty<>(70);

  @SliderSetting(min = 0, max = 6, steps = 1)
  private final ConfigProperty<Integer> messageSpacing = new ConfigProperty<>(2);

  @SliderSetting(min = 50, max = 1000, steps = 50)
  private final ConfigProperty<Integer> maxMessages = new ConfigProperty<>(300);

  @SwitchSetting
  private final ConfigProperty<Boolean> hideVanillaChat = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> ownChatInput = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> showClock = new ConfigProperty<>(false);

  @SwitchSetting
  private final ConfigProperty<Boolean> roundedCorners = new ConfigProperty<>(false);

  @SliderSetting(min = 1, max = 10, steps = 1)
  private final ConfigProperty<Integer> cornerRadius = new ConfigProperty<>(4);

  // Chat tabs
  @SettingSection("tabs")
  private final ConfigProperty<List<TabConfig>> tabs = new ConfigProperty<>(new ArrayList<>());

  @SwitchSetting
  private final ConfigProperty<Boolean> allowTabMoving = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> restHidesOtherTabs = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> showSystemMessages = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> showMoneyMessages = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> showFriendRequests = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> showTeleportRequests = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> showRealNames = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> showAnnouncements = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> showSkullMessages = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> itemPreview = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> showBoosters = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> showBoostersInChat = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> teleportButtons = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> passTasks = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> passTaskSound = new ConfigProperty<>(true);

  @DropdownSetting
  private final ConfigProperty<AdvertSound> passTaskSoundType =
      new ConfigProperty<>(AdvertSound.LEVEL_UP);

  // More
  @SettingSection("misc")
  @SwitchSetting
  private final ConfigProperty<Boolean> showTimestamps = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> hideEmptyArrowLines = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> unreadIndicator = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> onlyOnOpsucht = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> advertReminder = new ConfigProperty<>(true);

  @SliderSetting(min = 1, max = 60, steps = 1)
  private final ConfigProperty<Integer> advertReminderMinutes = new ConfigProperty<>(15);

  @SwitchSetting
  private final ConfigProperty<Boolean> advertReminderSound = new ConfigProperty<>(true);

  @DropdownSetting
  private final ConfigProperty<AdvertSound> advertReminderSoundType =
      new ConfigProperty<>(AdvertSound.PLING);

  @SliderSetting(min = 0, max = 100, steps = 5)
  private final ConfigProperty<Integer> advertReminderVolume = new ConfigProperty<>(100);

  @SliderSetting(min = 0, max = 60, steps = 1)
  private final ConfigProperty<Integer> fadeOutSeconds = new ConfigProperty<>(0);

  @KeyBindSetting
  private final ConfigProperty<Key> hudEditorKey = new ConfigProperty<>(Key.NONE);

  @TextFieldSetting
  private final ConfigProperty<String> warpNames = new ConfigProperty<>("spot");

  @TextFieldSetting
  private final ConfigProperty<String> serverNames =
      new ConfigProperty<>("Cb1,Cb2,Cb3,Cb4,Cb5,Cb6");

  @SwitchSetting
  private final ConfigProperty<Boolean> debugLog = new ConfigProperty<>(false);

  // Position of the chat on the screen, set by the addon's HUD editor: 0 = left/top edge,
  // 1 = right/bottom edge, -1 = not set yet. Not shown in the settings.
  private final ConfigProperty<Float> chatPositionX = new ConfigProperty<>(-1.0F);

  private final ConfigProperty<Float> chatPositionY = new ConfigProperty<>(-1.0F);

  // Version of the stored chat position; older positions are replaced by the default once.
  private final ConfigProperty<Integer> chatPositionVersion = new ConfigProperty<>(0);

  // Last player of a private message, for "{last}" in send prefixes.
  private final ConfigProperty<String> lastPrivatePartner = new ConfigProperty<>("");

  // Running boosters read from the booster menu (id,level,end,name;...), see BoosterTimes.
  private final ConfigProperty<String> boosterState = new ConfigProperty<>("");

  // Seconds of the fade-out while it is switched off in the HUD editor (fadeOutSeconds is 0
  // then), so switching it on again brings back the last time.
  private final ConfigProperty<Integer> fadeOutLastSeconds = new ConfigProperty<>(10);

  // Set once the clock in the tab bar was switched off for existing installations.
  private final ConfigProperty<Boolean> clockDefaultApplied = new ConfigProperty<>(false);

  // Set once the default send prefixes were given to existing clan and MSG tabs.
  private final ConfigProperty<Boolean> sendPrefixDefaultsApplied = new ConfigProperty<>(false);

  // Set once the old MSG default "/msg {last} " was changed to "/msg ".
  private final ConfigProperty<Boolean> msgPrefixWithoutLast = new ConfigProperty<>(false);

  @Exclude
  private static Runnable resetTabsAction;

  @Exclude
  private static Runnable openHudEditorAction;

  @Override
  public ConfigProperty<Boolean> enabled() {
    return this.enabled;
  }

  public ConfigProperty<Integer> backgroundOpacity() {
    return this.backgroundOpacity;
  }

  public ConfigProperty<Integer> messageSpacing() {
    return this.messageSpacing;
  }

  public ConfigProperty<Integer> maxMessages() {
    return this.maxMessages;
  }

  public ConfigProperty<Boolean> hideVanillaChat() {
    return this.hideVanillaChat;
  }

  public ConfigProperty<List<TabConfig>> tabs() {
    return this.tabs;
  }

  public ConfigProperty<Boolean> ownChatInput() {
    return this.ownChatInput;
  }

  public ConfigProperty<Boolean> showClock() {
    return this.showClock;
  }

  public ConfigProperty<Boolean> restHidesOtherTabs() {
    return this.restHidesOtherTabs;
  }

  public ConfigProperty<Boolean> allowTabMoving() {
    return this.allowTabMoving;
  }

  public ConfigProperty<Boolean> showTimestamps() {
    return this.showTimestamps;
  }

  public ConfigProperty<Boolean> hideEmptyArrowLines() {
    return this.hideEmptyArrowLines;
  }

  public ConfigProperty<Integer> chatPositionVersion() {
    return this.chatPositionVersion;
  }

  public ConfigProperty<Boolean> clockDefaultApplied() {
    return this.clockDefaultApplied;
  }

  public ConfigProperty<String> lastPrivatePartner() {
    return this.lastPrivatePartner;
  }

  public ConfigProperty<Boolean> sendPrefixDefaultsApplied() {
    return this.sendPrefixDefaultsApplied;
  }

  public ConfigProperty<Boolean> msgPrefixWithoutLast() {
    return this.msgPrefixWithoutLast;
  }

  public ConfigProperty<Float> chatPositionX() {
    return this.chatPositionX;
  }

  public ConfigProperty<Float> chatPositionY() {
    return this.chatPositionY;
  }

  public ConfigProperty<Boolean> unreadIndicator() {
    return this.unreadIndicator;
  }

  public ConfigProperty<Boolean> onlyOnOpsucht() {
    return this.onlyOnOpsucht;
  }

  public ConfigProperty<Boolean> advertReminder() {
    return this.advertReminder;
  }

  public ConfigProperty<Integer> advertReminderMinutes() {
    return this.advertReminderMinutes;
  }

  public ConfigProperty<AdvertSound> advertReminderSoundType() {
    return this.advertReminderSoundType;
  }

  public ConfigProperty<Integer> advertReminderVolume() {
    return this.advertReminderVolume;
  }

  public ConfigProperty<Boolean> advertReminderSound() {
    return this.advertReminderSound;
  }

  public ConfigProperty<String> warpNames() {
    return this.warpNames;
  }

  public ConfigProperty<String> serverNames() {
    return this.serverNames;
  }

  public ConfigProperty<Boolean> debugLog() {
    return this.debugLog;
  }

  public ConfigProperty<Boolean> roundedCorners() {
    return this.roundedCorners;
  }

  public ConfigProperty<Integer> cornerRadius() {
    return this.cornerRadius;
  }

  public ConfigProperty<Boolean> showTeleportRequests() {
    return this.showTeleportRequests;
  }

  public ConfigProperty<Boolean> showRealNames() {
    return this.showRealNames;
  }

  public ConfigProperty<Boolean> showAnnouncements() {
    return this.showAnnouncements;
  }

  public ConfigProperty<Boolean> showSkullMessages() {
    return this.showSkullMessages;
  }

  public ConfigProperty<Boolean> itemPreview() {
    return this.itemPreview;
  }

  public ConfigProperty<Boolean> showBoosters() {
    return this.showBoosters;
  }

  public ConfigProperty<Boolean> showBoostersInChat() {
    return this.showBoostersInChat;
  }

  public ConfigProperty<Boolean> teleportButtons() {
    return this.teleportButtons;
  }

  public ConfigProperty<String> boosterState() {
    return this.boosterState;
  }

  public ConfigProperty<Boolean> passTasks() {
    return this.passTasks;
  }

  public ConfigProperty<Boolean> passTaskSound() {
    return this.passTaskSound;
  }

  public ConfigProperty<AdvertSound> passTaskSoundType() {
    return this.passTaskSoundType;
  }

  public ConfigProperty<Boolean> showFriendRequests() {
    return this.showFriendRequests;
  }

  public ConfigProperty<Boolean> showMoneyMessages() {
    return this.showMoneyMessages;
  }

  public ConfigProperty<Boolean> showSystemMessages() {
    return this.showSystemMessages;
  }

  public ConfigProperty<Integer> fadeOutLastSeconds() {
    return this.fadeOutLastSeconds;
  }

  public ConfigProperty<Integer> fadeOutSeconds() {
    return this.fadeOutSeconds;
  }

  /**
   * Called by the addon once the tab manager exists, so the settings button can reach it.
   *
   * @param resetTabsAction what the "reset tabs" button runs
   */
  public void setResetTabsAction(Runnable resetTabsAction) {
    OpsuchtChatConfig.resetTabsAction = resetTabsAction;
  }

  @MethodOrder(after = "restHidesOtherTabs")
  @ButtonSetting
  public void resetTabs(Setting setting) {
    if (OpsuchtChatConfig.resetTabsAction != null) {
      OpsuchtChatConfig.resetTabsAction.run();
    }
  }

  public ConfigProperty<Key> hudEditorKey() {
    return this.hudEditorKey;
  }

  /**
   * Called by the addon, so the settings button can open the HUD editor.
   *
   * @param openHudEditorAction what the "open HUD editor" button runs
   */
  public void setOpenHudEditorAction(Runnable openHudEditorAction) {
    OpsuchtChatConfig.openHudEditorAction = openHudEditorAction;
  }

  @MethodOrder(after = "enabled")
  @ButtonSetting
  public void openHudEditor(Setting setting) {
    if (OpsuchtChatConfig.openHudEditorAction != null) {
      OpsuchtChatConfig.openHudEditorAction.run();
    }
  }
}
