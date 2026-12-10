package de.amando.opsuchtchat.core.listener;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.booster.BoosterTimes;
import de.amando.opsuchtchat.core.booster.BoosterType;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.serializer.plain.PlainTextComponentSerializer;
import net.labymod.api.client.gui.screen.ScreenInstance;
import net.labymod.api.client.gui.screen.container.ContainerScreenView;
import net.labymod.api.client.gui.screen.container.ContainerSlotView;
import net.labymod.api.client.world.item.ItemStack;
import net.labymod.api.configuration.exception.ConfigurationSaveException;
import net.labymod.api.event.Phase;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.lifecycle.GameTickEvent;

/**
 * Reads the running boosters while the OPSUCHT booster menu (/booster) is open: every booster has
 * a status pane above or below it ("Booster aktiv" with level and end time, or "Nicht aktiv").
 * The result is kept in {@link BoosterTimes} and stored with the settings, so the remaining time
 * stays known after a restart.
 *
 * <p>Only reads what the menu shows. Nothing is clicked and nothing is sent.</p>
 */
public class BoosterListener {

  private static final int SCAN_TICKS = 10;
  private static final int COLUMNS = 9;
  private static final String MENU_TITLE = "» Booster";
  // The end time in the menu is German server time.
  private static final ZoneId SERVER_ZONE = ZoneId.of("Europe/Berlin");

  private final OpsuchtChatAddon addon;
  private int ticks;

  public BoosterListener(OpsuchtChatAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onGameTick(GameTickEvent event) {
    if (event.phase() != Phase.POST || ++this.ticks % SCAN_TICKS != 0) {
      return;
    }
    BoosterTimes times = this.addon.boosterTimes();
    long now = System.currentTimeMillis();
    boolean changed = times.removeExpired(now);

    if (this.addon.isActive()) {
      ScreenInstance screen = Laby.labyAPI().minecraft().minecraftWindow().currentScreen();
      ContainerScreenView view = screen == null ? null : ContainerScreenView.of(screen);
      if (view != null && plain(view.title()).trim().endsWith(MENU_TITLE)) {
        changed |= this.scan(view, times, now);
      }
    }

    if (changed) {
      this.addon.configuration().boosterState().set(times.serialize());
      try {
        this.addon.saveConfiguration();
      } catch (ConfigurationSaveException exception) {
        this.addon.logger().warn("Could not save the OPSUCHT Chat settings", exception);
      }
    }
  }

  private boolean scan(ContainerScreenView view, BoosterTimes times, long now) {
    int count = view.slotCount();
    ItemStack[] items = new ItemStack[count];
    int size = 0;
    for (int i = 0; i < count; i++) {
      ContainerSlotView slot = view.slot(i);
      if (slot == null || slot.section() != ContainerSlotView.Section.CONTAINER) {
        continue;
      }
      int index = slot.sectionIndex();
      if (index >= 0 && index < count) {
        items[index] = slot.itemStack();
        size = Math.max(size, index + 1);
      }
    }

    boolean changed = false;
    for (int i = 0; i < size; i++) {
      ItemStack stack = items[i];
      if (stack == null || stack.isAir()) {
        continue;
      }
      String name = plain(stack.getDisplayName());
      if (!BoosterTimes.isStatus(name)) {
        continue;
      }
      BoosterType type = typeAt(items, size, i + COLUMNS);
      if (type == null) {
        type = typeAt(items, size, i - COLUMNS);
      }
      if (type == null) {
        continue;
      }
      List<String> lines = new ArrayList<>();
      lines.add(name);
      for (Component line : stack.getTooltipLines(false)) {
        lines.add(plain(line));
      }
      if (times.update(type, lines, now, SERVER_ZONE)) {
        changed = true;
        if (this.addon.configuration().debugLog().get()) {
          this.addon.logger().info("Booster " + type.id() + ": " + String.join(" | ", lines));
        }
      }
    }
    return changed;
  }

  private static BoosterType typeAt(ItemStack[] items, int size, int index) {
    if (index < 0 || index >= size || items[index] == null || items[index].isAir()) {
      return null;
    }
    return BoosterType.byServerName(plain(items[index].getDisplayName()));
  }

  private static String plain(Component component) {
    return component == null ? "" : PlainTextComponentSerializer.plainText().serialize(component);
  }
}
