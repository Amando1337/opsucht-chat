package de.amando.opsuchtchat.core.listener;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.OpsuchtChatConfig;
import de.amando.opsuchtchat.core.chat.ChatEntry;
import de.amando.opsuchtchat.core.pass.PassTasks;
import java.util.ArrayList;
import java.util.List;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.format.NamedTextColor;
import net.labymod.api.client.component.serializer.plain.PlainTextComponentSerializer;
import net.labymod.api.client.world.BossBar;
import net.labymod.api.client.world.ClientWorld;
import net.labymod.api.event.Phase;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.lifecycle.GameTickEvent;
import net.labymod.api.event.client.network.server.ServerDisconnectEvent;
import net.labymod.api.event.client.network.server.ServerSwitchEvent;
import net.labymod.api.event.client.network.server.SubServerSwitchEvent;
import net.labymod.api.event.client.world.WorldLeaveEvent;
import net.labymod.api.util.I18n;

/**
 * Reads the pass task boss bars ("Spawner abbauen - 3 verbleibend") and notes in the OPSUCHT tab
 * when one is done: "OPSUCHT Chat » Pass-Aufgabe geschafft: Spawner abbauen ✔". Only shown to
 * the player, nothing is sent.
 */
public class PassTaskListener {

  private static final int TICKS_BETWEEN_CHECKS = 2;
  private static final long SERVER_NOTE_MILLIS = 5_000L;

  private final OpsuchtChatAddon addon;
  private final PassTasks tasks = new PassTasks();
  private int ticks;
  private String lastDescription = "";

  public PassTaskListener(OpsuchtChatAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onGameTick(GameTickEvent event) {
    if (event.phase() != Phase.POST || ++this.ticks < TICKS_BETWEEN_CHECKS) {
      return;
    }
    this.ticks = 0;
    OpsuchtChatConfig config = this.addon.configuration();
    if (!this.addon.isActive() || !config.passTasks().get()) {
      this.tasks.clear();
      return;
    }
    ClientWorld world = Laby.labyAPI().minecraft().clientWorld();
    if (world == null || world.bossBarRegistry() == null) {
      this.tasks.clear();
      return;
    }
    List<PassTasks.Bar> bars = new ArrayList<>();
    StringBuilder description = new StringBuilder();
    for (BossBar bar : List.copyOf(world.bossBarRegistry().getBossBars())) {
      Component name = bar.displayName();
      String text = name == null ? "" : PlainTextComponentSerializer.plainText().serialize(name);
      float progress = -1.0F;
      if (bar.progressHandler() != null) {
        progress = bar.progressHandler().getProgress();
      }
      String id = bar.getIdentifier() == null ? text : bar.getIdentifier().toString();
      bars.add(new PassTasks.Bar(id, text, progress));
      description.append(" [").append(text).append(" | ")
          .append(Math.round(progress * 100.0F)).append("%]");
    }
    if (config.debugLog().get() && !description.toString().equals(this.lastDescription)) {
      // Troubleshooting: every change of the boss bars, to see how a finished task looks.
      this.addon.logger().info("Boss bars:" + description);
    }
    this.lastDescription = description.toString();
    for (String task : this.tasks.updateBars(bars, System.currentTimeMillis())) {
      this.report(config, task);
    }
  }

  private void report(OpsuchtChatConfig config, String task) {
    long serverNote = this.addon.tabManager().lastPassTaskDone();
    if (serverNote > 0L && System.currentTimeMillis() - serverNote <= SERVER_NOTE_MILLIS) {
      // The server said so itself just now: no second note.
      return;
    }
    String text = I18n.translate("opsuchtchat.passTask.done", task);
    Component message = Component.empty()
        .append(Component.text("OPSUCHT Chat", NamedTextColor.LIGHT_PURPLE))
        .append(Component.text(" » ", NamedTextColor.DARK_GRAY))
        .append(Component.text(text + " ", NamedTextColor.GREEN))
        .append(Component.text("✔", NamedTextColor.GREEN));
    ChatEntry entry = new ChatEntry(message, "OPSUCHT Chat » " + text + " ✔",
        System.currentTimeMillis());
    entry.markOwnReply();
    this.addon.tabManager().addMessage(entry);
    if (config.passTaskSound().get()) {
      AdvertReminderListener.playSound(config.passTaskSoundType().get(), 1.0F);
    }
  }

  // A new world or server shows other bars: forget the counts, report nothing.

  @Subscribe
  public void onWorldLeave(WorldLeaveEvent event) {
    this.tasks.clear();
  }

  @Subscribe
  public void onDisconnect(ServerDisconnectEvent event) {
    this.tasks.clear();
  }

  @Subscribe
  public void onSwitch(ServerSwitchEvent event) {
    this.tasks.clear();
  }

  @Subscribe
  public void onSubServerSwitch(SubServerSwitchEvent event) {
    this.tasks.clear();
  }
}
