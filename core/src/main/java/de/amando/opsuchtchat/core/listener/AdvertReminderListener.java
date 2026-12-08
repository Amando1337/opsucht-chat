package de.amando.opsuchtchat.core.listener;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.OpsuchtChatConfig;
import de.amando.opsuchtchat.core.advert.AdvertSound;
import de.amando.opsuchtchat.core.advert.AdvertTimer;
import de.amando.opsuchtchat.core.chat.ChatEntry;
import de.amando.opsuchtchat.core.tab.TabTemplate;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.event.ClickEvent;
import net.labymod.api.client.component.event.HoverEvent;
import net.labymod.api.client.component.format.NamedTextColor;
import net.labymod.api.event.Phase;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.chat.ChatMessageSendEvent;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.labymod.api.util.I18n;

/**
 * Reminds the player in the MSG tab that an advert is possible again (see {@link AdvertTimer}).
 * The reminder is a local line only the player sees; a click on it puts "/werbung " into the
 * input line. Nothing is ever sent by the addon (OPSUCHT rule).
 */
public class AdvertReminderListener {

  private static final long MILLIS_PER_MINUTE = 60_000L;
  private static final String ADVERT_COMMAND = "/werbung ";

  private final OpsuchtChatAddon addon;
  private final AdvertTimer timer = new AdvertTimer();

  public AdvertReminderListener(OpsuchtChatAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onGameTick(GameTickEvent event) {
    if (event.phase() != Phase.POST) {
      return;
    }
    OpsuchtChatConfig config = this.addon.configuration();
    boolean active = config.enabled().get() && config.advertReminder().get()
        && this.addon.isOnOpsucht();
    if (this.timer.update(active, System.currentTimeMillis(), this.intervalMillis())) {
      this.remind(config);
    }
  }

  @Subscribe
  public void onChatMessageSend(ChatMessageSendEvent event) {
    if (!event.isCancelled()) {
      this.addon.tabManager().messageSent(event.getMessage());
      this.messageSent(event.getMessage());
    }
  }

  /**
   * A message the player sent (normal chat or the addon's own input): "/werbung" restarts the
   * timer.
   */
  public void messageSent(String message) {
    if (AdvertTimer.isAdvertCommand(message)) {
      this.timer.advertSent(System.currentTimeMillis(), this.intervalMillis());
    }
  }

  private long intervalMillis() {
    return Math.max(1, this.addon.configuration().advertReminderMinutes().get())
        * MILLIS_PER_MINUTE;
  }

  private void remind(OpsuchtChatConfig config) {
    String text = I18n.translate("opsuchtchat.advertReminder.message");
    String click = I18n.translate("opsuchtchat.advertReminder.click");
    Component message = Component.empty()
        .append(Component.text("OPSUCHT Chat", NamedTextColor.LIGHT_PURPLE))
        .append(Component.text(" » ", NamedTextColor.DARK_GRAY))
        .append(Component.text(text + " ", NamedTextColor.YELLOW))
        .append(Component.text(click, NamedTextColor.GREEN)
            .clickEvent(ClickEvent.suggestCommand(ADVERT_COMMAND))
            .hoverEvent(HoverEvent.showText(Component.text(
                I18n.translate("opsuchtchat.advertReminder.hover")))));
    String plainText = "OPSUCHT Chat » " + text + " " + click;
    this.addon.tabManager().addMessage(
        new ChatEntry(message, plainText, System.currentTimeMillis(), TabTemplate.MSG));
    if (config.advertReminderSound().get()) {
      playSound(config);
    }
  }

  /**
   * Plays the chosen reminder sound at the chosen volume, only for this player. Also used by the
   * HUD editor to preview the sound. An unknown sound falls back to the pling.
   */
  public static void playSound(OpsuchtChatConfig config) {
    float volume = Math.max(0, Math.min(100, config.advertReminderVolume().get())) / 100.0F;
    playSound(config.advertReminderSoundType().get(), volume);
  }

  /**
   * Plays a sound at a volume from 0 to 1, only for this player. An unknown sound falls back to
   * the pling.
   */
  public static void playSound(AdvertSound chosen, float volume) {
    if (volume <= 0.0F) {
      return;
    }
    AdvertSound sound = chosen;
    if (sound == null) {
      sound = AdvertSound.PLING;
    }
    try {
      Laby.labyAPI().minecraft().sounds().playSound(sound.location(), volume, 1.0F);
    } catch (RuntimeException exception) {
      Laby.labyAPI().minecraft().sounds().playSound(AdvertSound.PLING.location(), volume, 1.0F);
    }
  }
}
