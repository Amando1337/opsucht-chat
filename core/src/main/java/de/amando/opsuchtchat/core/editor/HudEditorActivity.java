package de.amando.opsuchtchat.core.editor;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.OpsuchtChatConfig;
import de.amando.opsuchtchat.core.advert.AdvertSound;
import de.amando.opsuchtchat.core.listener.AdvertReminderListener;
import de.amando.opsuchtchat.core.tab.ChatTab;
import de.amando.opsuchtchat.core.tab.TabConfig;
import de.amando.opsuchtchat.core.widget.ChatHudWidget;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.format.TextDecoration;
import net.labymod.api.client.gui.icon.Icon;
import net.labymod.api.client.gui.icon.catalog.IconsCommon;
import net.labymod.api.client.gui.icon.catalog.IconsMods;
import net.labymod.api.client.gui.screen.state.RoundedData;
import net.labymod.api.client.gfx.pipeline.renderer.text.TextRenderingOptions;
import net.labymod.api.client.gui.mouse.MutableMouse;
import net.labymod.api.client.gui.screen.Parent;
import net.labymod.api.client.gui.screen.ScreenContext;
import net.labymod.api.client.gui.screen.activity.Activity;
import net.labymod.api.client.gui.screen.activity.AutoActivity;
import net.labymod.api.client.gui.screen.key.InputType;
import net.labymod.api.client.gui.screen.key.Key;
import net.labymod.api.client.gui.screen.key.MouseButton;
import net.labymod.api.client.gui.screen.state.ClipShape;
import net.labymod.api.client.gui.screen.state.ScreenCanvas;
import net.labymod.api.client.gui.window.Window;
import net.labymod.api.configuration.exception.ConfigurationSaveException;
import net.labymod.api.configuration.loader.property.ConfigProperty;
import net.labymod.api.util.I18n;

/**
 * The addon's own "HUD editor": a dark panel on the right with the most used chat settings,
 * changed live while the chat stays visible behind it as a preview. Every control writes the same
 * config properties as the LabyMod addon settings, so both always show the same values.
 *
 * <p>The panel is drawn directly onto the screen canvas instead of being built from LabyMod
 * widgets and a stylesheet: it only needs headers, sliders, switches and two buttons, and drawing
 * them like the chat widget keeps the look consistent without an LSS file.</p>
 *
 * <p>Position: the sliders show where the chat currently is (in percent of the screen) and move it
 * through the HUD widget configuration. The chat can also be dragged with the mouse while the
 * editor is open.</p>
 */
@AutoActivity
public class HudEditorActivity extends Activity {

  private static final float PANEL_WIDTH = 230.0F;
  private static final float PANEL_MARGIN = 8.0F;
  private static final float PADDING = 6.0F;
  private static final float HEADER_HEIGHT = 36.0F;
  private static final float FOOTER_HEIGHT = 30.0F;
  /** Gap above a section box plus its title line. */
  private static final float SECTION_GAP = 8.0F;
  private static final float SECTION_TITLE_HEIGHT = 16.0F;
  private static final float SECTION_BOTTOM = 4.0F;
  private static final float SECTION_ICON_SIZE = 12.0F;
  private static final float ROW_INDENT = 22.0F;
  private static final float ROW_RIGHT = 6.0F;
  private static final float SWITCH_ROW_HEIGHT = 12.0F;
  private static final float SLIDER_ROW_HEIGHT = 12.0F;
  private static final float BUTTON_PAIR_HEIGHT = 14.0F;
  private static final float DEFAULT_CHAT_HEIGHT = 160.0F;
  private static final float DEFAULT_CHAT_WIDTH = 320.0F;
  private static final float MIN_CHAT_WIDTH = 150.0F;
  private static final float MIN_CHAT_HEIGHT = 60.0F;
  private static final float HANDLE_SIZE = 4.0F;
  private static final float HANDLE_GRAB = 4.0F;
  private static final int RESIZE_RIGHT = 1;
  private static final int RESIZE_TOP = 2;
  private static final float SWITCH_WIDTH = 16.0F;
  private static final float SWITCH_HEIGHT = 8.0F;
  private static final float BUTTON_HEIGHT = 18.0F;
  private static final float CLOSE_SIZE = 14.0F;
  private static final float TITLE_ICON_SIZE = 20.0F;
  private static final long RESET_CONFIRM_MILLIS = 3000L;

  private static final int PANEL_BACKGROUND = 0xEB120E1C;
  private static final int PANEL_BORDER = 0xFFA855F7;
  private static final int SECTION_BACKGROUND = 0x8C221C30;
  private static final int SECTION_BORDER = 0x30FFFFFF;
  private static final int TEXT_COLOR = 0xFFFFFFFF;
  private static final int SUBTITLE_COLOR = 0xFFB4B4C4;
  private static final int VALUE_COLOR = 0xFFE0E0EA;
  private static final int TRACK_COLOR = 0xFF3A3A48;
  private static final int SLIDER_COLOR = 0xFFA855F7;
  private static final int SWITCH_ON_COLOR = 0xFF22D3EE;
  private static final int SWITCH_OFF_COLOR = 0xFF4A4A58;
  private static final int CLOSE_BACKGROUND = 0xFF1E1A28;
  private static final int CLOSE_BORDER = 0xFF6B6B7B;
  private static final int RESET_BACKGROUND = 0xFF2A2835;
  private static final int BUTTON_OUTLINE = 0xFF6B6B7B;
  private static final int WARNING_COLOR = 0xFFE11D48;

  private static final int COLOR_POSITION = 0xFFA855F7;
  private static final int COLOR_APPEARANCE = 0xFF22D3EE;
  private static final int COLOR_TABS = 0xFF22C55E;
  private static final int COLOR_MISC = 0xFFEAB308;

  private static final RoundedData PANEL_SHAPE = RoundedData.builder()
      .setRadius(6.0F).setBorderThickness(1.5F).setBorderColor(PANEL_BORDER).build();
  private static final RoundedData SECTION_SHAPE = RoundedData.builder()
      .setRadius(4.0F).setBorderThickness(1.0F).setBorderColor(SECTION_BORDER).build();
  private static final RoundedData BUTTON_SHAPE = RoundedData.builder().setRadius(4.0F).build();
  private static final RoundedData RESET_SHAPE = RoundedData.builder()
      .setRadius(4.0F).setBorderThickness(1.0F).setBorderColor(BUTTON_OUTLINE).build();
  private static final RoundedData RESET_ARMED_SHAPE = RoundedData.builder()
      .setRadius(4.0F).setBorderThickness(1.0F).setBorderColor(WARNING_COLOR).build();
  private static final RoundedData CLOSE_SHAPE = RoundedData.builder()
      .setRadius(3.0F).setBorderThickness(1.0F).setBorderColor(CLOSE_BORDER).build();
  private static final RoundedData SWITCH_SHAPE = RoundedData.builder()
      .setRadius(SWITCH_HEIGHT / 2.0F).build();
  private static final RoundedData TRACK_SHAPE = RoundedData.builder().setRadius(1.0F).build();

  private static final Component TITLE = Component.translatable("opsuchtchat.editor.title")
      .decorate(TextDecoration.BOLD);
  private static final Component SUBTITLE = Component.translatable("opsuchtchat.editor.subtitle");
  private static final Component CLOSE = Component.text("\u00D7");
  private static final Component SAVE = Component.translatable("opsuchtchat.editor.save");
  private static final Component RESET = Component.translatable("opsuchtchat.editor.reset");
  private static final Component RESET_CONFIRM =
      Component.translatable("opsuchtchat.editor.resetConfirm");

  private final OpsuchtChatAddon addon;
  private final List<Row> rows = new ArrayList<>();
  private int builtForTabs = -1;

  // Layout of the last frame, in scaled screen pixels.
  private float panelX;
  private float panelY;
  private float panelHeight;
  private float contentTop;
  private float contentBottom;
  private float scroll;
  private float contentHeight;

  private SliderRow draggedSlider;
  private boolean draggingChat;
  /** Edge of the chat being dragged to resize it: RESIZE_RIGHT, RESIZE_TOP or both, 0 = none. */
  private int resizeEdge;
  private float resizeLeft;
  private float resizeBottom;
  private float dragOffsetX;
  private float dragOffsetY;
  private long resetArmedMillis;

  public HudEditorActivity(OpsuchtChatAddon addon) {
    super(false);
    this.addon = addon;
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  /**
   * Closes the editor again with a log warning instead of crashing the game if LabyMod cannot set
   * up this screen.
   */
  @Override
  public void initialize(Parent parent) {
    try {
      super.initialize(parent);
    } catch (RuntimeException exception) {
      this.addon.logger().warn("Could not open the OPSUCHT Chat HUD editor", exception);
      Laby.labyAPI().minecraft().executeNextTick(this::close);
    }
  }

  @Override
  public void onOpenScreen() {
    super.onOpenScreen();
    this.addon.setHudEditorOpen(true);
  }

  @Override
  public void onCloseScreen() {
    super.onCloseScreen();
    this.addon.setHudEditorOpen(false);
    // Closing with X or Esc keeps the changes, like "Save".
    this.save();
  }

  // ---------------------------------------------------------------------------------------------
  // Rows
  // ---------------------------------------------------------------------------------------------

  private void buildRows() {
    OpsuchtChatConfig config = this.addon.configuration();
    List<TabConfig> tabs = config.tabs().get();
    if (this.builtForTabs == tabs.size() && !this.rows.isEmpty()) {
      return;
    }
    this.builtForTabs = tabs.size();
    this.rows.clear();
    ChatHudWidget widget = this.addon.chatWidget();

    this.rows.add(new SectionRow("position", IconsMods.MOVE_WIDGET, COLOR_POSITION));
    this.rows.add(new SliderRow("positionX", 0, 100, "%",
        () -> this.positionPercent(true),
        value -> this.setPositionPercent(true, value)));
    this.rows.add(new SliderRow("positionY", 0, 100, "%",
        () -> this.positionPercent(false),
        value -> this.setPositionPercent(false, value)));
    this.rows.add(new ButtonPairRow("cornerTopLeft", "cornerTopRight",
        () -> widget.moveToCorner(false, false), () -> widget.moveToCorner(true, false)));
    this.rows.add(new ButtonPairRow("cornerBottomLeft", "cornerBottomRight",
        () -> widget.moveToCorner(false, true), () -> widget.moveToCorner(true, true)));

    this.rows.add(new SectionRow("appearance", IconsCommon.EYE, COLOR_APPEARANCE));
    this.rows.add(new SliderRow("size", 50, 200, "%",
        () -> Math.round(widget.scale() * 100.0F),
        value -> widget.setScale(value / 100.0F)));
    this.rows.add(new SliderRow("width", (int) MIN_CHAT_WIDTH, 600, "",
        () -> Math.round(widget.chatWidth()),
        value -> this.resizeKeepingBottomLeft(value, widget.chatHeight())));
    this.rows.add(new SliderRow("height", (int) MIN_CHAT_HEIGHT, 400, "",
        () -> Math.round(widget.chatHeight()),
        value -> this.resizeKeepingBottomLeft(widget.chatWidth(), value)));
    this.rows.add(new HintRow("resizeHint"));
    this.rows.add(new SliderRow("opacity", 0, 100, "%",
        () -> config.backgroundOpacity().get(),
        value -> config.backgroundOpacity().set(value)));
    this.rows.add(new SliderRow("spacing", 0, 6, "",
        () -> config.messageSpacing().get(),
        value -> config.messageSpacing().set(value)));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.chatVisible"),
        config.enabled()));
    // Fade-out: the setting "fade out after X seconds" (0 = off) as a switch and a slider; the
    // slider keeps its seconds while the switch is off.
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.fadeOut"),
        () -> config.fadeOutSeconds().get() > 0,
        on -> {
          if (on) {
            config.fadeOutSeconds().set(this.fadeOutSeconds());
          } else {
            config.fadeOutLastSeconds().set(this.fadeOutSeconds());
            config.fadeOutSeconds().set(0);
          }
        }));
    this.rows.add(new SliderRow("fadeOutAfter", 3, 60, "s",
        this::fadeOutSeconds,
        value -> {
          config.fadeOutLastSeconds().set(value);
          if (config.fadeOutSeconds().get() > 0) {
            config.fadeOutSeconds().set(value);
          }
        }));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.roundedCorners"),
        config.roundedCorners()));
    this.rows.add(new SliderRow("cornerRadius", 1, 10, "",
        () -> config.cornerRadius().get(),
        value -> config.cornerRadius().set(value)));

    this.rows.add(new SectionRow("tabs", IconsCommon.CHAT_BUBBLE, COLOR_TABS));
    for (TabConfig tab : tabs) {
      String name = tab.name().get();
      Component label = Component.translatable("opsuchtchat.editor.tabVisible",
          name == null || name.isEmpty()
              ? Component.translatable("opsuchtchat.settings.tab.unnamed")
              : Component.text(name));
      this.rows.add(new SwitchRow(label, tab.visible()));
    }
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.allowTabMoving"),
        config.allowTabMoving()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.showSystemMessages"),
        config.showSystemMessages()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.showMoneyMessages"),
        config.showMoneyMessages()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.showFriendRequests"),
        config.showFriendRequests()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.showTeleportRequests"),
        config.showTeleportRequests()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.showRealNames"),
        config.showRealNames()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.showAnnouncements"),
        config.showAnnouncements()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.showSkullMessages"),
        config.showSkullMessages()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.itemPreview"),
        config.itemPreview()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.showBoosters"),
        config.showBoosters()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.showBoostersInChat"),
        config.showBoostersInChat()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.teleportButtons"),
        config.teleportButtons()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.passTasks"),
        config.passTasks()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.passTaskSound"),
        config.passTaskSound()));
    this.rows.add(new SoundRow("passTaskSoundType", config.passTaskSoundType(),
        () -> AdvertReminderListener.playSound(config.passTaskSoundType().get(), 1.0F)));

    this.rows.add(new SectionRow("misc", IconsCommon.GEAR, COLOR_MISC));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.showClock"),
        config.showClock()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.showTimestamps"),
        config.showTimestamps()));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.unreadIndicator"),
        config.unreadIndicator()));

    // Same properties as in the addon settings, so both stay in step.
    this.rows.add(new SectionRow("advert", IconsCommon.SOUND, COLOR_MISC));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.advertReminder"),
        config.advertReminder()));
    this.rows.add(new SliderRow("advertMinutes", 1, 60, "",
        () -> config.advertReminderMinutes().get(),
        value -> config.advertReminderMinutes().set(value)));
    this.rows.add(new SwitchRow(Component.translatable("opsuchtchat.editor.advertSound"),
        config.advertReminderSound()));
    this.rows.add(new SoundRow(config));
    this.rows.add(new SliderRow("advertVolume", 0, 100, "%",
        () -> config.advertReminderVolume().get(),
        value -> config.advertReminderVolume().set(value)));
  }

  /** The fade-out time: the active one, or the remembered one while the fade-out is off. */
  private int fadeOutSeconds() {
    OpsuchtChatConfig config = this.addon.configuration();
    int seconds = config.fadeOutSeconds().get();
    if (seconds <= 0) {
      seconds = config.fadeOutLastSeconds().get();
    }
    return Math.max(3, Math.min(60, seconds));
  }

  private boolean fullyVisible(Row row) {
    return row.y >= this.contentTop - 0.5F && row.y + row.height() <= this.contentBottom + 0.5F;
  }

  private static Window window() {
    return Laby.labyAPI().minecraft().minecraftWindow();
  }

  private int positionPercent(boolean horizontal) {
    ChatHudWidget widget = this.addon.chatWidget();
    float screen = horizontal ? window().getScaledWidth() : window().getScaledHeight();
    float size = horizontal ? widget.screenWidth() : widget.screenHeight();
    float position = horizontal ? widget.screenX() : widget.screenY();
    float range = screen - size;
    if (range <= 0.0F) {
      return 0;
    }
    return Math.round(Math.max(0.0F, Math.min(1.0F, position / range)) * 100.0F);
  }

  /**
   * 0 % = left/top edge, 100 % = right/bottom edge of the screen, so the chat always stays on it.
   */
  private void setPositionPercent(boolean horizontal, int percent) {
    ChatHudWidget widget = this.addon.chatWidget();
    float rangeX = Math.max(0.0F, window().getScaledWidth() - widget.screenWidth());
    float rangeY = Math.max(0.0F, window().getScaledHeight() - widget.screenHeight());
    float x = horizontal ? rangeX * percent / 100.0F : widget.screenX();
    float y = horizontal ? widget.screenY() : rangeY * percent / 100.0F;
    widget.moveTo(x, y);
  }

  // ---------------------------------------------------------------------------------------------
  // Rendering
  // ---------------------------------------------------------------------------------------------

  @Override
  public void render(ScreenContext context) {
    this.buildRows();
    ScreenCanvas canvas = context.canvas();
    MutableMouse mouse = context.mouse();
    this.renderResizeHandles(canvas, (float) mouse.getXDouble(), (float) mouse.getYDouble());
    float screenWidth = window().getScaledWidth();
    float screenHeight = window().getScaledHeight();

    this.panelX = screenWidth - PANEL_WIDTH - PANEL_MARGIN;
    this.panelY = PANEL_MARGIN;
    this.panelHeight = screenHeight - PANEL_MARGIN * 2.0F;
    this.contentTop = this.panelY + HEADER_HEIGHT;
    this.contentBottom = this.panelY + this.panelHeight - FOOTER_HEIGHT;

    canvas.submitRelativeRoundedRect(this.panelX, this.panelY, PANEL_WIDTH, this.panelHeight,
        PANEL_BACKGROUND, PANEL_SHAPE);

    // Header: gear, title, subtitle, close button.
    float titleX = this.panelX + PADDING + TITLE_ICON_SIZE + 6.0F;
    canvas.submitIcon(IconsCommon.GEAR, this.panelX + PADDING + 2.0F, this.panelY + 8.0F,
        TITLE_ICON_SIZE, TITLE_ICON_SIZE, false, COLOR_POSITION);
    canvas.submitComponent(TITLE, titleX, this.panelY + 9.0F, TEXT_COLOR,
        TextRenderingOptions.SHADOW);
    canvas.submitComponent(SUBTITLE, titleX, this.panelY + 20.0F, SUBTITLE_COLOR,
        TextRenderingOptions.SHADOW);
    float closeY = this.closeY();
    canvas.submitRelativeRoundedRect(this.closeX(), closeY, CLOSE_SIZE, CLOSE_SIZE,
        CLOSE_BACKGROUND, CLOSE_SHAPE);
    canvas.submitComponent(CLOSE, this.closeX() + (CLOSE_SIZE - canvas.getTextWidth(CLOSE)) / 2.0F,
        closeY + (CLOSE_SIZE - canvas.getLineHeight()) / 2.0F + 1.0F, TEXT_COLOR,
        TextRenderingOptions.SHADOW);

    // Sections with their rows, scrollable.
    this.contentHeight = 0.0F;
    for (Row row : this.rows) {
      this.contentHeight += row.height();
    }
    this.contentHeight += SECTION_BOTTOM;
    this.clampScroll();

    float y = this.contentTop - this.scroll;
    for (Row row : this.rows) {
      row.y = y;
      y += row.height();
    }

    canvas.pushClipShape(ClipShape.rect(this.panelX, this.contentTop, PANEL_WIDTH,
        this.contentBottom - this.contentTop));
    float boxX = this.panelX + PADDING;
    float boxWidth = PANEL_WIDTH - PADDING * 2.0F;
    for (int i = 0; i < this.rows.size(); i++) {
      if (!(this.rows.get(i) instanceof SectionRow section)) {
        continue;
      }
      int last = i;
      while (last + 1 < this.rows.size() && !(this.rows.get(last + 1) instanceof SectionRow)) {
        last++;
      }
      Row lastRow = this.rows.get(last);
      float top = section.y + SECTION_GAP;
      float bottom = lastRow.y + lastRow.height() + SECTION_BOTTOM;
      // Text is not cut by the clip shape, so boxes are trimmed to the visible area and only
      // rows that are fully visible are drawn; nothing reaches under the header or footer.
      float visibleTop = Math.max(top, this.contentTop);
      float visibleBottom = Math.min(bottom, this.contentBottom);
      if (visibleBottom > visibleTop) {
        canvas.submitRelativeRoundedRect(boxX, visibleTop, boxWidth, visibleBottom - visibleTop,
            SECTION_BACKGROUND, SECTION_SHAPE);
      }
      if (this.fullyVisible(section)) {
        section.render(canvas, boxX, section.y, boxWidth);
      }
    }
    float rowX = this.rowX();
    float rowWidth = this.rowWidth();
    for (Row row : this.rows) {
      if (!(row instanceof SectionRow) && this.fullyVisible(row)) {
        row.render(canvas, rowX, row.y, rowWidth);
      }
    }
    canvas.popClipShape();

    // Footer buttons.
    float buttonY = this.buttonY();
    float buttonWidth = this.buttonWidth();
    float saveX = this.panelX + PADDING;
    float resetX = saveX + buttonWidth + PADDING;
    canvas.submitRelativeRoundedRect(saveX, buttonY, buttonWidth, BUTTON_HEIGHT, COLOR_POSITION,
        BUTTON_SHAPE);
    this.button(canvas, IconsCommon.CHECK, SAVE, saveX, buttonY, buttonWidth, TEXT_COLOR);

    boolean armed = this.isResetArmed();
    canvas.submitRelativeRoundedRect(resetX, buttonY, buttonWidth, BUTTON_HEIGHT,
        RESET_BACKGROUND, armed ? RESET_ARMED_SHAPE : RESET_SHAPE);
    this.button(canvas, IconsCommon.REFRESH, armed ? RESET_CONFIRM : RESET, resetX, buttonY,
        buttonWidth, armed ? WARNING_COLOR : TEXT_COLOR);
  }

  /**
   * Draws an icon and a label centred on a button.
   */
  private void button(
      ScreenCanvas canvas,
      Icon icon,
      Component text,
      float x,
      float y,
      float width,
      int color
  ) {
    float iconSize = 9.0F;
    float textWidth = canvas.getTextWidth(text);
    float contentWidth = iconSize + 4.0F + textWidth;
    float startX = x + (width - contentWidth) / 2.0F;
    canvas.submitIcon(icon, startX, y + (BUTTON_HEIGHT - iconSize) / 2.0F, iconSize, iconSize,
        false, color);
    canvas.submitComponent(text, startX + iconSize + 4.0F,
        y + (BUTTON_HEIGHT - canvas.getLineHeight()) / 2.0F + 1.0F, color,
        TextRenderingOptions.SHADOW);
  }

  private float rowX() {
    return this.panelX + PADDING + ROW_INDENT;
  }

  private float rowWidth() {
    return PANEL_WIDTH - PADDING * 2.0F - ROW_INDENT - ROW_RIGHT;
  }

  private float closeX() {
    return this.panelX + PANEL_WIDTH - PADDING - CLOSE_SIZE;
  }

  private float closeY() {
    return this.panelY + PADDING;
  }

  private float buttonY() {
    return this.panelY + this.panelHeight - FOOTER_HEIGHT + (FOOTER_HEIGHT - BUTTON_HEIGHT) / 2.0F;
  }

  private float buttonWidth() {
    return (PANEL_WIDTH - PADDING * 3.0F) / 2.0F;
  }

  private void clampScroll() {
    float max = Math.max(0.0F, this.contentHeight - (this.contentBottom - this.contentTop));
    this.scroll = Math.max(0.0F, Math.min(max, this.scroll));
  }

  private boolean isResetArmed() {
    return System.currentTimeMillis() - this.resetArmedMillis < RESET_CONFIRM_MILLIS;
  }

  // ---------------------------------------------------------------------------------------------
  // Input
  // ---------------------------------------------------------------------------------------------

  @Override
  public boolean mouseClicked(MutableMouse mouse, MouseButton mouseButton) {
    if (!mouseButton.isLeft()) {
      return true;
    }
    float x = (float) mouse.getXDouble();
    float y = (float) mouse.getYDouble();

    if (!this.isInsidePanel(x, y)) {
      ChatHudWidget widget = this.addon.chatWidget();
      int edge = this.resizeEdgeAt(widget, x, y);
      if (edge != 0) {
        this.resizeEdge = edge;
        this.resizeLeft = widget.screenX();
        this.resizeBottom = widget.screenY() + widget.screenHeight();
        return true;
      }
      if (widget.containsScreenPoint(x, y)) {
        this.draggingChat = true;
        this.dragOffsetX = x - widget.screenX();
        this.dragOffsetY = y - widget.screenY();
      }
      return true;
    }

    if (y >= this.closeY() && y < this.closeY() + CLOSE_SIZE && x >= this.closeX()
        && x < this.closeX() + CLOSE_SIZE) {
      this.close();
      return true;
    }

    float buttonY = this.buttonY();
    if (y >= buttonY && y < buttonY + BUTTON_HEIGHT) {
      float saveX = this.panelX + PADDING;
      float resetX = saveX + this.buttonWidth() + PADDING;
      if (x >= saveX && x < saveX + this.buttonWidth()) {
        this.close();
      } else if (x >= resetX && x < resetX + this.buttonWidth()) {
        if (this.isResetArmed()) {
          this.resetArmedMillis = 0L;
          this.resetToDefaults();
        } else {
          this.resetArmedMillis = System.currentTimeMillis();
        }
      }
      return true;
    }

    if (y < this.contentTop || y >= this.contentBottom) {
      return true;
    }
    for (Row row : this.rows) {
      if (y >= row.y && y < row.y + row.height()) {
        if (row instanceof SliderRow slider) {
          this.draggedSlider = slider;
          slider.setFromMouse(x, this.rowX(), this.rowWidth());
        } else if (row instanceof SwitchRow switchRow) {
          switchRow.toggle();
        } else if (row instanceof SoundRow soundRow) {
          soundRow.click(x, this.rowX(), this.rowWidth());
        } else if (row instanceof ButtonPairRow buttons) {
          buttons.click(x, this.rowX(), this.rowWidth());
        }
        break;
      }
    }
    return true;
  }

  @Override
  public boolean mouseDragged(MutableMouse mouse, MouseButton button, double deltaX,
      double deltaY) {
    float x = (float) mouse.getXDouble();
    float y = (float) mouse.getYDouble();
    if (this.draggedSlider != null) {
      this.draggedSlider.setFromMouse(x, this.rowX(), this.rowWidth());
      return true;
    }
    if (this.resizeEdge != 0) {
      this.resizeChat(x, y);
      return true;
    }
    if (this.draggingChat) {
      ChatHudWidget widget = this.addon.chatWidget();
      float maxX = Math.max(0.0F, window().getScaledWidth() - widget.screenWidth());
      float maxY = Math.max(0.0F, window().getScaledHeight() - widget.screenHeight());
      widget.moveTo(Math.max(0.0F, Math.min(maxX, x - this.dragOffsetX)),
          Math.max(0.0F, Math.min(maxY, y - this.dragOffsetY)));
      return true;
    }
    return super.mouseDragged(mouse, button, deltaX, deltaY);
  }

  /**
   * Which resize handle of the chat is at the point: the right edge changes the width, the top
   * edge the height (the bottom stays above the hotbar), the top right corner both.
   */
  private int resizeEdgeAt(ChatHudWidget widget, float x, float y) {
    if (!widget.wasRenderedRecently()) {
      return 0;
    }
    float left = widget.screenX();
    float top = widget.screenY();
    float right = left + widget.screenWidth();
    float bottom = top + widget.screenHeight();
    boolean nearRight = Math.abs(x - right) <= HANDLE_GRAB && y >= top - HANDLE_GRAB && y <= bottom;
    boolean nearTop = Math.abs(y - top) <= HANDLE_GRAB && x >= left && x <= right + HANDLE_GRAB;
    return (nearRight ? RESIZE_RIGHT : 0) | (nearTop ? RESIZE_TOP : 0);
  }

  /**
   * Resizes the chat with the mouse. The left edge and the bottom edge stay where they are.
   */
  private void resizeChat(float x, float y) {
    ChatHudWidget widget = this.addon.chatWidget();
    float unit = widget.chatWidth() <= 0.0F ? 1.0F : widget.screenWidth() / widget.chatWidth();
    if (unit <= 0.0F) {
      return;
    }
    float width = widget.chatWidth();
    float height = widget.chatHeight();
    if ((this.resizeEdge & RESIZE_RIGHT) != 0) {
      float maxWidth = (window().getScaledWidth() - this.resizeLeft) / unit;
      width = Math.max(MIN_CHAT_WIDTH, Math.min(maxWidth, (x - this.resizeLeft) / unit));
      widget.setChatWidth(width);
    }
    if ((this.resizeEdge & RESIZE_TOP) != 0) {
      float maxHeight = this.resizeBottom / unit;
      height = Math.max(MIN_CHAT_HEIGHT, Math.min(maxHeight, (this.resizeBottom - y) / unit));
      widget.setChatHeight(height);
    }
    widget.moveTo(this.resizeLeft, this.resizeBottom - height * unit);
  }

  /**
   * Sets the chat size from the sliders; the bottom left corner stays where it is.
   */
  private void resizeKeepingBottomLeft(float width, float height) {
    ChatHudWidget widget = this.addon.chatWidget();
    float unit = widget.chatWidth() <= 0.0F ? 1.0F : widget.screenWidth() / widget.chatWidth();
    float left = widget.screenX();
    float bottom = widget.screenY() + widget.screenHeight();
    widget.setChatWidth(width);
    widget.setChatHeight(height);
    widget.moveTo(left, bottom - widget.chatHeight() * unit);
  }

  /**
   * Small handles in the colour of the active tab on the right edge, the top edge and the top
   * right corner of the chat; the one under the mouse is drawn larger.
   */
  private void renderResizeHandles(ScreenCanvas canvas, float mouseX, float mouseY) {
    ChatHudWidget widget = this.addon.chatWidget();
    if (!widget.wasRenderedRecently()) {
      return;
    }
    ChatTab active = this.addon.tabManager().activeTab();
    int color = active == null ? COLOR_POSITION : active.color();
    float left = widget.screenX();
    float top = widget.screenY();
    float right = left + widget.screenWidth();
    float bottom = top + widget.screenHeight();
    int hover = this.resizeEdge != 0 ? this.resizeEdge : this.resizeEdgeAt(widget, mouseX, mouseY);

    canvas.submitRelativeOutlineRect(left, top, right - left, bottom - top, 1.0F,
        color, color);
    this.handle(canvas, right, (top + bottom) / 2.0F, color, hover == RESIZE_RIGHT);
    this.handle(canvas, (left + right) / 2.0F, top, color, hover == RESIZE_TOP);
    this.handle(canvas, right, top, color, hover == (RESIZE_RIGHT | RESIZE_TOP));
  }

  private void handle(ScreenCanvas canvas, float x, float y, int color, boolean hovered) {
    float size = hovered ? HANDLE_SIZE + 2.0F : HANDLE_SIZE;
    canvas.submitRelativeRect(x - size / 2.0F, y - size / 2.0F, size, size,
        hovered ? TEXT_COLOR : color);
  }

  @Override
  public boolean mouseReleased(MutableMouse mouse, MouseButton mouseButton) {
    this.draggedSlider = null;
    this.draggingChat = false;
    this.resizeEdge = 0;
    return true;
  }

  @Override
  public boolean mouseScrolled(MutableMouse mouse, double scrollDelta) {
    if (this.isInsidePanel((float) mouse.getXDouble(), (float) mouse.getYDouble())) {
      this.scroll -= (float) scrollDelta * 12.0F;
      this.clampScroll();
    }
    return true;
  }

  @Override
  public boolean keyPressed(Key key, InputType type) {
    if (key == Key.ESCAPE) {
      this.close();
      return true;
    }
    return true;
  }

  @Override
  public boolean charTyped(Key key, char character) {
    return true;
  }

  private boolean isInsidePanel(float x, float y) {
    return x >= this.panelX && x < this.panelX + PANEL_WIDTH
        && y >= this.panelY && y < this.panelY + this.panelHeight;
  }

  private void close() {
    window().displayScreenRaw(null);
  }

  private void save() {
    try {
      this.addon.saveConfiguration();
    } catch (ConfigurationSaveException exception) {
      this.addon.logger().error("Could not save the OPSUCHT Chat settings", exception);
    }
    Laby.labyAPI().hudWidgetRegistry().saveConfig();
  }

  /**
   * Resets every value of this editor: appearance, tab visibility, the switches, size and the
   * position (bottom left, like the normal chat).
   */
  private void resetToDefaults() {
    OpsuchtChatConfig config = this.addon.configuration();
    config.backgroundOpacity().reset();
    config.messageSpacing().reset();
    config.enabled().reset();
    config.fadeOutSeconds().reset();
    config.fadeOutLastSeconds().reset();
    config.roundedCorners().reset();
    config.cornerRadius().reset();
    config.allowTabMoving().reset();
    config.showSystemMessages().reset();
    config.showMoneyMessages().reset();
    config.showFriendRequests().reset();
    config.showTeleportRequests().reset();
    config.showRealNames().reset();
    config.showAnnouncements().reset();
    config.showSkullMessages().reset();
    config.itemPreview().reset();
    config.showBoosters().reset();
    config.showBoostersInChat().reset();
    config.teleportButtons().reset();
    config.passTasks().reset();
    config.passTaskSound().reset();
    config.passTaskSoundType().reset();
    config.showClock().reset();
    config.showTimestamps().reset();
    config.unreadIndicator().reset();
    config.advertReminder().reset();
    config.advertReminderMinutes().reset();
    config.advertReminderSound().reset();
    config.advertReminderVolume().reset();
    config.advertReminderSoundType().reset();
    for (TabConfig tab : config.tabs().get()) {
      tab.visible().reset();
    }

    ChatHudWidget widget = this.addon.chatWidget();
    widget.setScale(1.0F);
    widget.setChatWidth(DEFAULT_CHAT_WIDTH);
    widget.setChatHeight(DEFAULT_CHAT_HEIGHT);
    // The drawn size changes with the next frame, so place it once that frame is drawn.
    Laby.labyAPI().minecraft().executeNextTick(() -> widget.moveToCorner(false, true));
  }

  // ---------------------------------------------------------------------------------------------
  // Row types
  // ---------------------------------------------------------------------------------------------

  private abstract static class Row {

    protected float y;

    abstract float height();

    abstract void render(ScreenCanvas canvas, float x, float y, float width);
  }

  /**
   * Title line of a section. The section box itself is drawn by the activity, because it spans
   * every row of the section.
   */
  private static final class SectionRow extends Row {

    private final Component label;
    private final Icon icon;
    private final int color;

    SectionRow(String key, Icon icon, int color) {
      this.label = Component.translatable("opsuchtchat.editor.section." + key)
          .decorate(TextDecoration.BOLD);
      this.icon = icon;
      this.color = color;
    }

    @Override
    float height() {
      return SECTION_GAP + SECTION_TITLE_HEIGHT;
    }

    @Override
    void render(ScreenCanvas canvas, float x, float y, float width) {
      float titleY = y + SECTION_GAP;
      canvas.submitIcon(this.icon, x + (ROW_INDENT - SECTION_ICON_SIZE) / 2.0F, titleY + 3.0F,
          SECTION_ICON_SIZE, SECTION_ICON_SIZE, false, this.color);
      canvas.submitComponent(this.label, x + ROW_INDENT, titleY + 5.0F, this.color,
          TextRenderingOptions.SHADOW);
    }
  }

  private static final class SwitchRow extends Row {

    private final Component label;
    private final Supplier<Boolean> getter;
    private final Consumer<Boolean> setter;

    SwitchRow(Component label, ConfigProperty<Boolean> property) {
      this(label, property::get, property::set);
    }

    SwitchRow(Component label, Supplier<Boolean> getter, Consumer<Boolean> setter) {
      this.label = Component.empty().append(label).append(Component.text(":"));
      this.getter = getter;
      this.setter = setter;
    }

    void toggle() {
      this.setter.accept(!Boolean.TRUE.equals(this.getter.get()));
    }

    @Override
    float height() {
      return SWITCH_ROW_HEIGHT;
    }

    @Override
    void render(ScreenCanvas canvas, float x, float y, float width) {
      boolean on = Boolean.TRUE.equals(this.getter.get());
      canvas.submitComponent(this.label, x, y + 2.0F, TEXT_COLOR, TextRenderingOptions.SHADOW);
      float switchX = x + width - SWITCH_WIDTH;
      float switchY = y + (SWITCH_ROW_HEIGHT - SWITCH_HEIGHT) / 2.0F;
      canvas.submitRelativeRoundedRect(switchX, switchY, SWITCH_WIDTH, SWITCH_HEIGHT,
          on ? SWITCH_ON_COLOR : SWITCH_OFF_COLOR, SWITCH_SHAPE);
      float radius = SWITCH_HEIGHT / 2.0F - 1.0F;
      float knobX = on ? switchX + SWITCH_WIDTH - SWITCH_HEIGHT / 2.0F : switchX + SWITCH_HEIGHT / 2.0F;
      canvas.submitCircle(knobX, switchY + SWITCH_HEIGHT / 2.0F, radius, TEXT_COLOR);
    }
  }

  /**
   * The reminder sound: "‹ name ›" switches through the sounds (and plays the new one), "▶" plays
   * the chosen sound again.
   */
  private static final class SoundRow extends Row {

    private static final float PLAY_WIDTH = 12.0F;
    private static final float ARROW_WIDTH = 10.0F;
    private static final int ARROW_COLOR = 0xFFA855F7;

    private final Component label;
    private final ConfigProperty<AdvertSound> property;
    private final Runnable preview;
    private float valueLeft;

    /** The advert reminder sound, previewed at the reminder volume. */
    SoundRow(OpsuchtChatConfig config) {
      this("advertSoundType", config.advertReminderSoundType(),
          () -> AdvertReminderListener.playSound(config));
    }

    SoundRow(String key, ConfigProperty<AdvertSound> property, Runnable preview) {
      this.label = Component.empty()
          .append(Component.translatable("opsuchtchat.editor." + key))
          .append(Component.text(":"));
      this.property = property;
      this.preview = preview;
    }

    private AdvertSound sound() {
      AdvertSound sound = this.property.get();
      return sound == null ? AdvertSound.PLING : sound;
    }

    void click(float mouseX, float x, float width) {
      if (mouseX >= x + width - PLAY_WIDTH) {
        this.preview.run();
        return;
      }
      int direction = mouseX < this.valueLeft + ARROW_WIDTH ? -1 : 1;
      this.property.set(this.sound().step(direction));
      this.preview.run();
    }

    @Override
    float height() {
      return SWITCH_ROW_HEIGHT;
    }

    @Override
    void render(ScreenCanvas canvas, float x, float y, float width) {
      canvas.submitComponent(this.label, x, y + 2.0F, TEXT_COLOR, TextRenderingOptions.SHADOW);
      float playX = x + width - PLAY_WIDTH;
      canvas.submitText("▶", playX + 2.0F, y + 2.0F, SWITCH_ON_COLOR,
          TextRenderingOptions.SHADOW);

      String name = I18n.translate(this.sound().translationKey());
      float nameWidth = canvas.getTextWidth(name);
      float right = playX - 4.0F;
      canvas.submitText("›", right - ARROW_WIDTH + 3.0F, y + 2.0F, ARROW_COLOR,
          TextRenderingOptions.SHADOW);
      float nameX = right - ARROW_WIDTH - nameWidth;
      canvas.submitText(name, nameX, y + 2.0F, VALUE_COLOR, TextRenderingOptions.SHADOW);
      this.valueLeft = nameX - ARROW_WIDTH;
      canvas.submitText("‹", this.valueLeft + 3.0F, y + 2.0F, ARROW_COLOR,
          TextRenderingOptions.SHADOW);
    }
  }

  /**
   * A short grey hint line.
   */
  private static final class HintRow extends Row {

    private final String key;

    HintRow(String key) {
      this.key = "opsuchtchat.editor." + key;
    }

    @Override
    float height() {
      // Room for two lines, so a hint wider than the panel wraps instead of being cut off.
      return SWITCH_ROW_HEIGHT * 2.0F;
    }

    @Override
    void render(ScreenCanvas canvas, float x, float y, float width) {
      String full = I18n.translate(this.key);
      String first = full;
      String second = "";
      while (canvas.getTextWidth(first) > width && first.lastIndexOf(' ') > 0) {
        int cut = first.lastIndexOf(' ');
        second = first.substring(cut + 1) + (second.isEmpty() ? "" : " " + second);
        first = first.substring(0, cut);
      }
      canvas.submitText(first, x, y + 2.0F, SUBTITLE_COLOR, TextRenderingOptions.SHADOW);
      if (!second.isEmpty()) {
        canvas.submitText(second, x, y + 2.0F + SWITCH_ROW_HEIGHT, SUBTITLE_COLOR,
            TextRenderingOptions.SHADOW);
      }
    }
  }

  /**
   * Two buttons side by side, for the corner quick choices of the position.
   */
  private static final class ButtonPairRow extends Row {

    private static final float GAP = 4.0F;

    private final Component leftLabel;
    private final Component rightLabel;
    private final Runnable leftAction;
    private final Runnable rightAction;

    ButtonPairRow(String leftKey, String rightKey, Runnable leftAction, Runnable rightAction) {
      this.leftLabel = Component.translatable("opsuchtchat.editor." + leftKey);
      this.rightLabel = Component.translatable("opsuchtchat.editor." + rightKey);
      this.leftAction = leftAction;
      this.rightAction = rightAction;
    }

    void click(float mouseX, float x, float width) {
      float half = (width - GAP) / 2.0F;
      if (mouseX < x + half) {
        this.leftAction.run();
      } else if (mouseX >= x + half + GAP) {
        this.rightAction.run();
      }
    }

    @Override
    float height() {
      return BUTTON_PAIR_HEIGHT;
    }

    @Override
    void render(ScreenCanvas canvas, float x, float y, float width) {
      float half = (width - GAP) / 2.0F;
      float buttonHeight = BUTTON_PAIR_HEIGHT - 2.0F;
      this.button(canvas, this.leftLabel, x, y, half, buttonHeight);
      this.button(canvas, this.rightLabel, x + half + GAP, y, half, buttonHeight);
    }

    private void button(ScreenCanvas canvas, Component label, float x, float y, float width,
        float height) {
      canvas.submitRelativeRoundedRect(x, y, width, height, RESET_BACKGROUND, BUTTON_SHAPE);
      float textWidth = canvas.getTextWidth(label);
      canvas.submitComponent(label, x + (width - textWidth) / 2.0F,
          y + (height - canvas.getLineHeight()) / 2.0F + 1.0F, TEXT_COLOR,
          TextRenderingOptions.SHADOW);
    }
  }

  /**
   * Label on the left, slider in the middle, value on the right, like in the mockup.
   */
  private static final class SliderRow extends Row {

    private static final float VALUE_WIDTH = 26.0F;
    private static final float KNOB_RADIUS = 3.5F;
    private static final float LABEL_GAP = 8.0F;
    private static final float MIN_TRACK_WIDTH = 30.0F;

    private final Component label;
    private final int min;
    private final int max;
    private final String unit;
    private final Supplier<Integer> getter;
    private final Consumer<Integer> setter;

    SliderRow(
        String key,
        int min,
        int max,
        String unit,
        Supplier<Integer> getter,
        Consumer<Integer> setter
    ) {
      this.label = Component.empty()
          .append(Component.translatable("opsuchtchat.editor." + key))
          .append(Component.text(":"));
      this.min = min;
      this.max = max;
      this.unit = unit;
      this.getter = getter;
      this.setter = setter;
    }

    /** Width of the label in the last frame; the track starts after it, so they never overlap. */
    private float labelWidth;

    private float trackX(float x, float width) {
      return x + Math.max(width * 0.48F, this.labelWidth + LABEL_GAP);
    }

    private float trackWidth(float x, float width) {
      return Math.max(MIN_TRACK_WIDTH, x + width - VALUE_WIDTH - 4.0F - this.trackX(x, width));
    }

    private int value() {
      Integer value = this.getter.get();
      return value == null ? this.min : Math.max(this.min, Math.min(this.max, value));
    }

    void setFromMouse(float mouseX, float x, float width) {
      float trackWidth = this.trackWidth(x, width);
      float fraction =
          Math.max(0.0F, Math.min(1.0F, (mouseX - this.trackX(x, width)) / trackWidth));
      int value = this.min + Math.round(fraction * (this.max - this.min));
      if (value != this.value()) {
        this.setter.accept(value);
      }
    }

    @Override
    float height() {
      return SLIDER_ROW_HEIGHT;
    }

    @Override
    void render(ScreenCanvas canvas, float x, float y, float width) {
      int value = this.value();
      this.labelWidth = canvas.getTextWidth(this.label);
      canvas.submitComponent(this.label, x, y + 2.0F, TEXT_COLOR, TextRenderingOptions.SHADOW);
      String text = value + this.unit;
      canvas.submitText(text, x + width - canvas.getTextWidth(text), y + 2.0F, VALUE_COLOR,
          TextRenderingOptions.SHADOW);

      float trackX = this.trackX(x, width);
      float trackWidth = this.trackWidth(x, width);
      float trackY = y + SLIDER_ROW_HEIGHT / 2.0F - 1.0F;
      float fraction = (value - this.min) / (float) Math.max(1, this.max - this.min);
      canvas.submitRelativeRoundedRect(trackX, trackY, trackWidth, 2.0F, TRACK_COLOR,
          TRACK_SHAPE);
      if (fraction > 0.0F) {
        canvas.submitRelativeRoundedRect(trackX, trackY, trackWidth * fraction, 2.0F,
            SLIDER_COLOR, TRACK_SHAPE);
      }
      canvas.submitCircle(trackX + trackWidth * fraction, trackY + 1.0F, KNOB_RADIUS,
          SLIDER_COLOR);
    }
  }
}
