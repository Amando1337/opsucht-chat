package de.amando.opsuchtchat.core.widget;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.booster.BoosterTimes;
import de.amando.opsuchtchat.core.booster.BoosterType;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.gui.hud.binding.category.HudWidgetCategory;
import net.labymod.api.client.gui.hud.hudwidget.text.TextHudWidget;
import net.labymod.api.client.gui.hud.hudwidget.text.TextHudWidgetConfig;
import net.labymod.api.client.gui.hud.hudwidget.text.TextLine;
import net.labymod.api.client.gui.hud.hudwidget.text.TextLine.State;
import net.labymod.api.client.gui.hud.position.HorizontalHudWidgetAlignment;
import net.labymod.api.util.bounds.area.RectangleAreaPosition;

/**
 * Shows the running OPSUCHT boosters with their level and remaining time, one line per booster
 * ("Job Schatz Chance: Stufe 4 · noch 3 T 2 Std"). The times come from the booster menu
 * (/booster), see {@link BoosterTimes}. Shown only on OPSUCHT, while a booster runs and while the
 * switch "Booster-Restzeit" is on.
 */
public class BoosterHudWidget extends TextHudWidget<TextHudWidgetConfig> {

  private static final BoosterType[] TYPES = BoosterType.values();
  private static final int UPDATE_TICKS = 20;
  private static final long MINUTE = 60_000L;
  private static final long HOUR = 60L * MINUTE;
  private static final long DAY = 24L * HOUR;

  private final OpsuchtChatAddon addon;
  private final TextLine[] lines = new TextLine[TYPES.length];
  private final long[] shownMinutes = new long[TYPES.length];
  private int ticks;

  public BoosterHudWidget(OpsuchtChatAddon addon, HudWidgetCategory category) {
    super("opsucht_booster");
    this.addon = addon;
    this.bindCategory(category);
  }

  @Override
  public void initializePreConfigured(TextHudWidgetConfig config) {
    super.initializePreConfigured(config);
    config.setEnabled(true);
    config.setAreaIdentifier(RectangleAreaPosition.TOP_LEFT);
    config.horizontalAlignment().set(HorizontalHudWidgetAlignment.LEFT);
    config.setParentToTailOfChainIn(RectangleAreaPosition.TOP_LEFT);
  }

  @Override
  public void load(TextHudWidgetConfig config) {
    super.load(config);
    for (int i = 0; i < TYPES.length; i++) {
      this.lines[i] = this.createLine(
          Component.translatable("opsuchtchat.booster.type." + TYPES[i].id()), Component.empty());
      this.lines[i].setState(State.HIDDEN);
      this.shownMinutes[i] = -1L;
    }
    this.refresh();
  }

  @Override
  public void onTick(boolean isEditorContext) {
    super.onTick(isEditorContext);
    if (++this.ticks % UPDATE_TICKS == 0) {
      this.refresh();
    }
  }

  private void refresh() {
    BoosterTimes times = this.addon.boosterTimes();
    long now = System.currentTimeMillis();
    for (int i = 0; i < TYPES.length; i++) {
      TextLine line = this.lines[i];
      if (line == null) {
        continue;
      }
      BoosterTimes.Active active = times == null ? null : times.get(TYPES[i], now);
      if (active == null) {
        line.setState(State.HIDDEN);
        this.shownMinutes[i] = -1L;
        continue;
      }
      long left = active.expiresAt() - now;
      long minutes = (left + MINUTE - 1L) / MINUTE;
      if (minutes != this.shownMinutes[i]) {
        this.shownMinutes[i] = minutes;
        line.updateAndFlush(value(active.level(), left));
      }
      line.setState(State.VISIBLE);
    }
  }

  /** "Stufe 4 · noch 3 T 2 Std" */
  private static Component value(int level, long left) {
    Component time;
    if (left >= DAY) {
      time = Component.translatable("opsuchtchat.booster.days",
          Component.text(left / DAY), Component.text((left % DAY) / HOUR));
    } else if (left >= HOUR) {
      time = Component.translatable("opsuchtchat.booster.hours",
          Component.text(left / HOUR), Component.text((left % HOUR) / MINUTE));
    } else {
      time = Component.translatable("opsuchtchat.booster.minutes",
          Component.text(Math.max(1L, (left + MINUTE - 1L) / MINUTE)));
    }
    return Component.translatable("opsuchtchat.booster.value", Component.text(level), time);
  }

  @Override
  public boolean isVisibleInGame() {
    BoosterTimes times = this.addon.boosterTimes();
    return this.addon.isActive()
        && this.addon.configuration().showBoosters().get()
        && times != null
        && times.anyActive(System.currentTimeMillis());
  }
}
