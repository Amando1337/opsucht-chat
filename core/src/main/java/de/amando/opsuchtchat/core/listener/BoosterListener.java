package de.amando.opsuchtchat.core.listener;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.booster.BoosterTimes;
import de.amando.opsuchtchat.core.booster.BoosterType;
import de.amando.opsuchtchat.core.chat.ChatEntry;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.format.NamedTextColor;
import net.labymod.api.client.component.format.TextColor;
import net.labymod.api.client.component.serializer.plain.PlainTextComponentSerializer;
import net.labymod.api.client.gui.screen.ScreenInstance;
import net.labymod.api.client.gui.screen.container.ContainerScreenView;
import net.labymod.api.client.gui.screen.container.ContainerSlotView;
import net.labymod.api.client.world.item.ItemStack;
import net.labymod.api.configuration.exception.ConfigurationSaveException;
import net.labymod.api.event.Phase;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.labymod.api.event.client.network.server.ServerJoinEvent;
import net.labymod.api.util.I18n;

/**
 * Reads the running boosters while the OPSUCHT booster menu (/booster) is open: every booster has
 * a status pane above or below it ("Booster aktiv" with level and end time, or "Nicht aktiv").
 * The result is kept in {@link BoosterTimes} and stored with the settings, so the remaining time
 * stays known after a restart.
 *
 * <p>With "Booster im Chat" on, the tab chat also gets a note (only the player sees it) when a
 * booster is found running, when one has run out, and a list of the running boosters a few
 * seconds after joining OPSUCHT.</p>
 *
 * <p>Only reads what the menu shows. Nothing is clicked and nothing is sent.</p>
 */
public class BoosterListener {

  private static final int SCAN_TICKS = 10;
  private static final int JOIN_NOTE_TICKS = 100;
  private static final int COLUMNS = 9;
  private static final String MENU_TITLE = "» Booster";
  // The end time in the menu is German server time.
  private static final ZoneId SERVER_ZONE = ZoneId.of("Europe/Berlin");
  // A booster whose end moved more than this was started again (the menu shows minutes).
  private static final long RESTART_MILLIS = 2L * 60_000L;
  private static final long MINUTE = 60_000L;
  private static final long HOUR = 60L * MINUTE;
  private static final long DAY = 24L * HOUR;

  private final OpsuchtChatAddon addon;
  private int ticks;
  private int joinNoteIn = -1;

  public BoosterListener(OpsuchtChatAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onServerJoin(ServerJoinEvent event) {
    this.joinNoteIn = JOIN_NOTE_TICKS;
  }

  @Subscribe
  public void onGameTick(GameTickEvent event) {
    if (event.phase() != Phase.POST) {
      return;
    }
    if (this.joinNoteIn > 0 && --this.joinNoteIn == 0) {
      this.joinNoteIn = -1;
      this.noteRunning();
    }
    if (++this.ticks % SCAN_TICKS != 0) {
      return;
    }
    BoosterTimes times = this.addon.boosterTimes();
    long now = System.currentTimeMillis();
    List<BoosterType> ended = times.removeExpired(now);
    boolean changed = !ended.isEmpty();
    for (BoosterType type : ended) {
      this.note(I18n.translate("opsuchtchat.booster.chat.ended", typeName(type)),
          NamedTextColor.GRAY);
    }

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
      BoosterTimes.Active before = times.get(type, now);
      if (times.update(type, lines, now, SERVER_ZONE)) {
        changed = true;
        if (this.addon.configuration().debugLog().get()) {
          this.addon.logger().info("Booster " + type.id() + ": " + String.join(" | ", lines));
        }
        BoosterTimes.Active after = times.get(type, now);
        if (after != null && (before == null || before.level() != after.level()
            || Math.abs(before.expiresAt() - after.expiresAt()) > RESTART_MILLIS)) {
          this.noteStarted(after, now);
        }
      }
    }
    return changed;
  }

  private void noteStarted(BoosterTimes.Active active, long now) {
    String left = timeLeft(active.expiresAt() - now);
    String text = active.activatedBy().isEmpty()
        ? I18n.translate("opsuchtchat.booster.chat.started", typeName(active.type()),
            active.level(), left)
        : I18n.translate("opsuchtchat.booster.chat.startedBy", typeName(active.type()),
            active.level(), left, active.activatedBy());
    this.note(text, NamedTextColor.AQUA);
  }

  /** The running boosters, a few seconds after joining OPSUCHT. */
  private void noteRunning() {
    BoosterTimes times = this.addon.boosterTimes();
    long now = System.currentTimeMillis();
    StringBuilder list = new StringBuilder();
    for (BoosterType type : BoosterType.values()) {
      BoosterTimes.Active active = times.get(type, now);
      if (active == null) {
        continue;
      }
      if (list.length() > 0) {
        list.append(", ");
      }
      list.append(I18n.translate("opsuchtchat.booster.chat.entry", typeName(type),
          active.level(), timeLeft(active.expiresAt() - now)));
    }
    if (list.length() > 0) {
      this.note(I18n.translate("opsuchtchat.booster.chat.running", list.toString()),
          NamedTextColor.AQUA);
    }
  }

  /** A line in the tab chat that only the player sees. */
  private void note(String text, TextColor color) {
    if (!this.addon.isActive() || !this.addon.configuration().showBoostersInChat().get()) {
      return;
    }
    Component message = Component.empty()
        .append(Component.text("OPSUCHT Chat", NamedTextColor.LIGHT_PURPLE))
        .append(Component.text(" » ", NamedTextColor.DARK_GRAY))
        .append(Component.text(text, color));
    ChatEntry entry = new ChatEntry(message, "OPSUCHT Chat » " + text,
        System.currentTimeMillis());
    entry.markOwnReply();
    this.addon.tabManager().addMessage(entry);
  }

  private static String typeName(BoosterType type) {
    return I18n.translate("opsuchtchat.booster.type." + type.id());
  }

  /** "3 T 2 Std", "1 Std 5 Min", "23 Min" */
  private static String timeLeft(long left) {
    if (left >= DAY) {
      return I18n.translate("opsuchtchat.booster.days", left / DAY, (left % DAY) / HOUR);
    }
    if (left >= HOUR) {
      return I18n.translate("opsuchtchat.booster.hours", left / HOUR, (left % HOUR) / MINUTE);
    }
    return I18n.translate("opsuchtchat.booster.minutes",
        Math.max(1L, (left + MINUTE - 1L) / MINUTE));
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
