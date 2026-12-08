package de.amando.opsuchtchat.core.listener;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.network.server.ServerDisconnectEvent;
import net.labymod.api.event.client.network.server.ServerSwitchEvent;

/**
 * Forgets the learned real names of nicked players when the player leaves the server or
 * switches to another one.
 */
public class ServerListener {

  private final OpsuchtChatAddon addon;

  public ServerListener(OpsuchtChatAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onDisconnect(ServerDisconnectEvent event) {
    this.addon.tabManager().realNames().clear();
  }

  @Subscribe
  public void onSwitch(ServerSwitchEvent event) {
    this.addon.tabManager().realNames().clear();
  }
}
