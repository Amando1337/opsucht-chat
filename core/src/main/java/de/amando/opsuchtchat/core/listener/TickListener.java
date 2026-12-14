package de.amando.opsuchtchat.core.listener;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import net.labymod.api.Laby;
import net.labymod.api.client.chat.advanced.AdvancedChatController;
import net.labymod.api.event.Phase;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.lifecycle.GameTickEvent;

/**
 * Picks up changes made in the addon settings (tab list, filters, message limit) once per tick.
 */
public class TickListener {

  private final OpsuchtChatAddon addon;

  public TickListener(OpsuchtChatAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onGameTick(GameTickEvent event) {
    if (event.phase() != Phase.POST) {
      return;
    }
    // Re-creates the default tabs if every tab was deleted in the settings list.
    this.addon.tabManager().ensureDefaults();
    this.addon.tabManager().sync();
    this.clearLabyModUnread();
  }

  /**
   * While the tab chat replaces the normal chat, LabyMod's own chat tabs get no messages, but an
   * unread counter from before (for example from the time before joining OPSUCHT) would still show
   * as a small badge at the bottom left. Sets those counters to 0; the tabs and their settings
   * stay as they are.
   */
  private void clearLabyModUnread() {
    if (!this.addon.replacesNormalChat()
        || !this.addon.configuration().hideVanillaChat().get()) {
      return;
    }
    AdvancedChatController controller = Laby.references().advancedChatController();
    if (controller == null) {
      return;
    }
    controller.forEachIngameChatTab(tab -> {
      if (tab.getUnread() > 0) {
        tab.resetUnread();
      }
      return false;
    });
  }
}
