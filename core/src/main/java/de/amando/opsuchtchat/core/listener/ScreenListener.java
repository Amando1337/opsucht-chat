package de.amando.opsuchtchat.core.listener;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.input.ChatInputActivity;
import net.labymod.api.Laby;
import net.labymod.api.client.gui.screen.NamedScreen;
import net.labymod.api.client.gui.screen.ScreenInstance;
import net.labymod.api.client.gui.screen.key.Key;
import net.labymod.api.client.options.MinecraftInputMapping;
import net.labymod.api.event.Priority;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.gui.screen.ScreenDisplayEvent;
import net.labymod.api.event.client.input.KeyEvent;
import net.labymod.api.event.client.input.KeyEvent.State;

/**
 * Opens the addon's own chat input instead of the Minecraft chat input while the tab chat is
 * active and its widget is switched on. The "in bed" chat screen is left alone because it has the
 * "Leave bed" button.
 *
 * <p>Minecraft opens the chat input with "/" already typed when the command key was pressed. The
 * event does not say which key opened it, so the last key press is remembered and compared with
 * the command key binding.</p>
 *
 * <p>Also opens the HUD editor with the key set in the addon settings (no key by default).</p>
 */
public class ScreenListener {

  private static final String COMMAND_MAPPING = "key.command";
  private static final long KEY_TO_SCREEN_MILLIS = 1000L;

  private final OpsuchtChatAddon addon;
  private long commandKeyMillis;

  public ScreenListener(OpsuchtChatAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onKey(KeyEvent event) {
    if (event.state() != State.PRESS
        || Laby.labyAPI().minecraft().minecraftWindow().currentScreen() != null) {
      return;
    }
    Key editorKey = this.addon.configuration().hudEditorKey().get();
    if (editorKey != null && editorKey != Key.NONE && editorKey == event.key()
        && this.addon.configuration().enabled().get()) {
      this.commandKeyMillis = 0L;
      this.addon.openHudEditor();
      return;
    }

    MinecraftInputMapping mapping =
        Laby.labyAPI().minecraft().options().getInputMapping(COMMAND_MAPPING);
    this.commandKeyMillis = mapping != null && mapping.key() == event.key()
        ? System.currentTimeMillis()
        : 0L;
  }

  @Subscribe(Priority.LATE)
  public void onScreenDisplay(ScreenDisplayEvent event) {
    ScreenInstance screen = event.getScreen();
    if (screen == null) {
      // A menu was closed, e.g. the /sell inventory: the server answers only now ("... verkauft
      // für ..."), so that answer counts as one to the player's own action.
      this.addon.tabManager().messageSent();
      return;
    }
    if (!this.addon.replacesNormalChat()
        || !this.addon.configuration().ownChatInput().get()
        || this.addon.isChatInputFailed()
        || !NamedScreen.CHAT_INPUT.isScreen(screen)) {
      return;
    }

    boolean command = System.currentTimeMillis() - this.commandKeyMillis < KEY_TO_SCREEN_MILLIS;
    this.commandKeyMillis = 0L;
    try {
      event.setScreen(new ChatInputActivity(this.addon, command ? "/" : ""));
    } catch (RuntimeException exception) {
      // Keep the normal chat input that Minecraft is opening.
      this.addon.disableChatInput(exception);
    }
  }
}
