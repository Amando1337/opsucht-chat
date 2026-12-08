package de.amando.opsuchtchat.core.listener;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.widget.ChatHudWidget;
import net.labymod.api.client.gui.mouse.MutableMouse;
import net.labymod.api.client.gui.screen.key.MouseButton;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.input.MouseButtonEvent;
import net.labymod.api.event.client.input.MouseButtonEvent.Action;
import net.labymod.api.event.client.input.MouseScrollEvent;

/**
 * Mouse input for the tab chat while the chat screen is open. Events are only cancelled when the
 * chat widget was actually hit, so everything else keeps working normally.
 */
public class InputListener {

  private final OpsuchtChatAddon addon;
  private boolean consumedPress;

  public InputListener(OpsuchtChatAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onMouseButton(MouseButtonEvent event) {
    if (event.action() == Action.RELEASE) {
      // Swallow the release that belongs to a press we consumed.
      if (this.consumedPress) {
        this.consumedPress = false;
        event.setCancelled(true);
      }
      return;
    }

    ChatHudWidget widget = this.addon.chatWidget();
    if (!this.addon.isActive() || widget == null || !widget.isInteractive()) {
      return;
    }

    MutableMouse mouse = event.mouse();
    MouseButton button = event.button();
    float x = widget.toLocalX(mouse.getXDouble());
    float y = widget.toLocalY(mouse.getYDouble());
    if (widget.mouseClicked(x, y, button.isLeft(), button.isRight())) {
      this.consumedPress = true;
      event.setCancelled(true);
    }
  }

  @Subscribe
  public void onMouseScroll(MouseScrollEvent event) {
    ChatHudWidget widget = this.addon.chatWidget();
    if (!this.addon.isActive() || widget == null || !widget.isInteractive()) {
      return;
    }

    MutableMouse mouse = event.mouse();
    float x = widget.toLocalX(mouse.getXDouble());
    float y = widget.toLocalY(mouse.getYDouble());
    if (widget.mouseScrolled(x, y, event.delta())) {
      event.setCancelled(true);
    }
  }
}
