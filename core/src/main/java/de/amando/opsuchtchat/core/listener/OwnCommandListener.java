package de.amando.opsuchtchat.core.listener;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.OpsuchtChatConfig;
import de.amando.opsuchtchat.core.chat.ChatEntry;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.format.NamedTextColor;
import net.labymod.api.client.world.item.ItemStack;
import net.labymod.api.event.Phase;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.entity.player.inventory.InventorySetSlotEvent;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.labymod.api.util.I18n;

/**
 * Local notes for the player's own /tpa and /skull when the server says nothing about them:
 * "OPSUCHT Chat » TPA an Name gesendet ✔" and "OPSUCHT Chat » Du hast den Kopf von Name bekommen
 * ✔" (when a player head lands in the inventory). Only shown to the player, nothing is sent.
 */
public class OwnCommandListener {

  private final OpsuchtChatAddon addon;

  public OwnCommandListener(OpsuchtChatAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onGameTick(GameTickEvent event) {
    if (event.phase() != Phase.POST) {
      return;
    }
    String target = this.addon.tabManager().takeUnansweredTeleport(System.currentTimeMillis());
    OpsuchtChatConfig config = this.addon.configuration();
    if (target != null && this.addon.isActive() && config.showTeleportRequests().get()) {
      this.note(I18n.translate("opsuchtchat.teleport.sent", target), true);
    }
  }

  @Subscribe
  public void onInventorySetSlot(InventorySetSlotEvent event) {
    ItemStack item = event.itemStack();
    if (item == null || !String.valueOf(item.getIdentifier()).contains("player_head")
        || !this.addon.isActive() || !this.addon.configuration().showSkullMessages().get()) {
      return;
    }
    String target = this.addon.tabManager().takeUnansweredSkull(System.currentTimeMillis());
    if (target == null) {
      return;
    }
    this.note(target.isEmpty()
        ? I18n.translate("opsuchtchat.skull.gotOwn")
        : I18n.translate("opsuchtchat.skull.got", target), false);
  }

  private void note(String text, boolean teleport) {
    Component message = Component.empty()
        .append(Component.text("OPSUCHT Chat", NamedTextColor.LIGHT_PURPLE))
        .append(Component.text(" » ", NamedTextColor.DARK_GRAY))
        .append(Component.text(text + " ", NamedTextColor.GREEN))
        .append(Component.text("✔", NamedTextColor.GREEN));
    ChatEntry entry = new ChatEntry(message, "OPSUCHT Chat » " + text + " ✔",
        System.currentTimeMillis());
    entry.markOwnReply();
    if (teleport) {
      entry.markTeleportRequest();
    } else {
      entry.markSkull();
    }
    this.addon.tabManager().addMessage(entry);
  }
}
