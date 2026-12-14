package de.amando.opsuchtchat.core.widget;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.OpsuchtChatConfig;
import de.amando.opsuchtchat.core.chat.ChatEntry;
import de.amando.opsuchtchat.core.chat.ChatText;
import de.amando.opsuchtchat.core.chat.LineFitter;
import de.amando.opsuchtchat.core.chat.RealNameDecorator;
import de.amando.opsuchtchat.core.chat.MessageBuffer;
import de.amando.opsuchtchat.core.item.ItemHoverBridge;
import de.amando.opsuchtchat.core.input.ChatInput;
import de.amando.opsuchtchat.core.input.ChatInputActivity;
import de.amando.opsuchtchat.core.tab.ChatTab;
import de.amando.opsuchtchat.core.tab.RealNames;
import de.amando.opsuchtchat.core.tab.TabManager;
import de.amando.opsuchtchat.core.tab.TabTemplate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.labymod.api.Laby;
import net.labymod.api.client.chat.ChatExecutor;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.event.ClickEvent;
import net.labymod.api.client.component.event.HoverEvent;
import net.labymod.api.client.component.format.NamedTextColor;
import net.labymod.api.client.component.format.Style;
import net.labymod.api.client.component.serializer.plain.PlainTextComponentSerializer;
import net.labymod.api.client.gfx.pipeline.renderer.text.TextRenderingOptions;
import net.labymod.api.client.gui.hud.binding.category.HudWidgetCategory;
import net.labymod.api.client.gui.hud.hudwidget.ResizeableHudWidget;
import net.labymod.api.client.gui.hud.hudwidget.ResizeableHudWidget.ResizeableHudWidgetConfig;
import net.labymod.api.client.gui.icon.catalog.IconsCommon;
import net.labymod.api.client.gui.mouse.MutableMouse;
import net.labymod.api.client.gui.screen.NamedScreen;
import net.labymod.api.client.gui.screen.ScreenContext;
import net.labymod.api.client.gui.screen.ScreenWrapper;
import net.labymod.api.client.gui.screen.key.Key;
import net.labymod.api.client.gui.screen.key.MouseButton;
import net.labymod.api.client.gui.screen.state.ClipShape;
import net.labymod.api.client.gui.screen.state.RoundedData;
import net.labymod.api.client.gui.screen.state.ScreenCanvas;
import net.labymod.api.client.gui.window.Window;
import net.labymod.api.client.render.font.ComponentRenderer;
import net.labymod.api.client.render.matrix.Stack;
import net.labymod.api.client.world.item.Item;
import net.labymod.api.client.world.item.ItemStack;
import net.labymod.api.util.bounds.area.RectangleAreaPosition;
import net.labymod.api.util.I18n;
import org.joml.Matrix4f;

/**
 * The tab chat as a resizable HUD widget, so position and size can be changed in the LabyMod HUD
 * editor. Draws a tab bar (coloured tabs, unread counter, "+" tab, clock) above a translucent
 * message area and, while the chat is open, the addon's own input line at the bottom.
 *
 * <p>Clicks and scrolling are handled by {@code InputListener} while the chat is open, keys by
 * {@link ChatInputActivity}. The widget remembers where it was drawn in the last frame so mouse
 * positions can be mapped back.</p>
 */
public class ChatHudWidget extends ResizeableHudWidget<ChatHudWidget.ChatWidgetConfig> {

  private static final float TAB_HEIGHT = 12.0F;
  private static final float TAB_PADDING = 4.0F;
  private static final float PLUS_WIDTH = 12.0F;
  private static final float GEAR_WIDTH = 12.0F;
  private static final String ELLIPSIS = "…";
  // The time prefix the addon puts in front of a message.
  // Wide enough that a message is only split at its own line breaks.
  private static final float UNWRAPPED_WIDTH = 100_000.0F;
  private static final float GEAR_SIZE = 8.0F;
  private static final float TEXT_PADDING = 2.0F;
  // Room below the newest message, so it does not touch the bottom edge.
  private static final float MESSAGE_BOTTOM_PADDING = 3.0F;
  private static final float INPUT_HEIGHT = 14.0F;
  private static final float INPUT_PADDING = 4.0F;
  /** Gap to the screen edge for the default position and the corner buttons. */
  private static final float DEFAULT_MARGIN = 2.0F;
  /** Room below the chat at the bottom corners, like the normal chat (hotbar). */
  private static final float DEFAULT_BOTTOM_MARGIN = 40.0F;
  // Hotbar (22) plus two rows of hearts/hunger/armour and some room for absorption hearts.
  private static final float HOTBAR_CLEARANCE = 62.0F;
  // Half the width of the hotbar and the bars above it, plus the off-hand slot.
  private static final float HOTBAR_HALF_WIDTH = 91.0F + 29.0F;
  // Stored with the chat position once a position at the old bottom place was lifted.
  private static final int RAISED_POSITION_VERSION = 3;
  private static final float MENU_ITEM_HEIGHT = 11.0F;
  private static final float MENU_PADDING = 4.0F;
  private static final float TOOLTIP_MAX_WIDTH = 220.0F;
  /** Room for the item icon (16 px) left of an item tooltip. */
  private static final float ITEM_ICON_SPACE = 20.0F;
  private static final float TOOLTIP_PADDING = 4.0F;
  /** Solid dark background, so the text behind does not show through. */
  private static final int TOOLTIP_BACKGROUND = 0xFA100010;
  private static final int TOOLTIP_ITEM_BORDER = 0xFF5000A0;
  private static final int PAGE_SCROLL = 5;
  private static final long FADE_DURATION_MILLIS = 1000L;
  private static final long CURSOR_BLINK_MILLIS = 500L;

  private static final int TEXT_COLOR = 0xFFFFFFFF;
  private static final int INACTIVE_TEXT_COLOR = 0xFFB0B0B0;
  private static final int DISABLED_TEXT_COLOR = 0xFF666666;
  private static final int PLACEHOLDER_COLOR = 0xFF8A8A8A;
  private static final int PREFIX_MISSING_COLOR = 0xFFF87171;
  private static final int MENU_BACKGROUND = 0xF0181818;
  private static final int MENU_BORDER = 0xFF3A3A3A;
  private static final int SELECTED_ITEM_BACKGROUND = 0x60FFFFFF;
  private static final int SELECTION_COLOR = 0x903B82F6;
  private static final int INPUT_BACKGROUND = 0xC0080808;
  private static final int UNREAD_BADGE_COLOR = 0xFFE11D48;
  private static final int BACKGROUND_RGB = 0x101010;

  private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

  private static final Component PLUS = Component.text("+");
  private static final String PLACEHOLDER_KEY = "opsuchtchat.input.placeholder";
  private static final String NAME_PLACEHOLDER_KEY = "opsuchtchat.input.namePlaceholder";
  private static final String REPLY_TARGET_KEY = "opsuchtchat.input.replyTarget";
  // A hint text shortened to fewer characters (including "…") is left out.
  private static final int MIN_PLACEHOLDER_LENGTH = 5;
  private static final Component MISSING_NAME =
      Component.translatable("opsuchtchat.input.missingName");
  private static final Component MOVE_LEFT = Component.translatable("opsuchtchat.menu.moveLeft");
  private static final Component MOVE_RIGHT = Component.translatable("opsuchtchat.menu.moveRight");
  private static final Component REMOVE = Component.translatable("opsuchtchat.menu.remove");

  private static final TabTemplate[] TEMPLATES = TabTemplate.values();

  private final OpsuchtChatAddon addon;
  // Corner radius of this frame, 0 while rounded corners are off.
  private float radius;
  private final Matrix4f pose = new Matrix4f();
  private boolean labyPoseKnown;
  private boolean draggedByLaby;
  private float lastLabyX;
  private float lastLabyY;
  private final Component[] templateLabels = new Component[TEMPLATES.length];
  private final List<ChatEntry> sampleEntries = new ArrayList<>();
  private final StyleLocator styleLocator = new StyleLocator();

  // Layout of the last frame, in widget coordinates.
  private final List<ChatTab> drawnTabs = new ArrayList<>();
  private float[] tabStart = new float[8];
  private float[] tabEnd = new float[8];
  private float[] tabWidth = new float[8];
  // Shortened send prefix and hint text of the input line.
  private final FittedText prefixFit = new FittedText();
  private final FittedText placeholderFit = new FittedText();
  // Where the tab completion list was drawn, for clicks.
  private float suggestionX;
  private float suggestionY;
  private float suggestionWidth;
  private int suggestionFirst;
  private int suggestionCount;
  private float suggestionTextWidth;
  private int suggestionWidthVersion = -1;
  private float[] tabExtra = new float[8];
  private final List<Component> drawnLines = new ArrayList<>();
  private float[] drawnLineY = new float[64];
  private final List<ChatEntry> drawnEntries = new ArrayList<>();
  private float plusStart;
  private float gearStart;
  private float inputTextStart = INPUT_PADDING;
  private float drawnWidth;
  private float drawnHeight;
  private float messagesBottom;
  private float scaleX = 1.0F;
  private float scaleY = 1.0F;
  private float offsetX;
  private float offsetY;
  private long lastRenderMillis;
  private boolean chatOpen;

  // Clock, rebuilt once per minute.
  private int clockMinute = -1;
  private Component clockLabel;

  // Input line: per-character x offsets of the current text.
  private String measuredInput;
  private float[] inputOffsets = new float[ChatInput.MAX_LENGTH + 1];

  // Hover tooltip of the last frame.
  private Object tooltipSource;
  private ItemStack tooltipItem;
  private boolean tooltipAdvanced;
  private String lastHoverDescription = "";
  private List<Component> tooltipLines;
  private float tooltipWidth;

  // Popup state.
  private PopupType popup = PopupType.NONE;
  private ChatTab contextTab;
  private float popupX;
  private float popupY;
  private float popupWidth;

  public ChatHudWidget(OpsuchtChatAddon addon, HudWidgetCategory category) {
    super("opsucht_chat", ChatWidgetConfig.class);
    this.addon = addon;
    this.bindCategory(category);

    for (int i = 0; i < TEMPLATES.length; i++) {
      this.templateLabels[i] = Component.translatable(TEMPLATES[i].getTranslationKey());
    }
  }

  /** Switched on from the start: LabyMod leaves new widgets off, which would show no chat. */
  @Override
  public void initializePreConfigured(ChatWidgetConfig config) {
    super.initializePreConfigured(config);
    config.setEnabled(true);
  }

  @Override
  public boolean isVisibleInGame() {
    return this.addon.isActive();
  }

  @Override
  public void render(ScreenContext context, boolean isEditorContext, float width, float height) {
    Stack stack = context.stack();
    stack.push();
    try {
      this.applyOwnPosition(context, isEditorContext, width, height);
      this.renderContent(context, isEditorContext, width, height);
    } finally {
      stack.pop();
    }
  }

  /**
   * Moves the drawing to the position stored by the addon (share of the free space on the screen),
   * so the chat stays exactly where it was put, also after a restart and with another window size.
   *
   * <p>Why not LabyMod's own HUD position: LabyMod sorts every widget into one of nine screen
   * areas. The chat is so large (often more than a third of the screen) that LabyMod puts it into
   * another area when it is dropped and shifts it by half its width, so it jumps away from the
   * place it was dropped (saved for example as "BOTTOM_RIGHT, x=-160"). The addon therefore keeps
   * its own position and draws the chat there, in the game and in LabyMod's HUD editor.</p>
   *
   * <p>Dragging in LabyMod's HUD editor still works: while the left mouse button is held and
   * LabyMod moves the widget, its position is taken over. When the button is released, LabyMod's
   * snap afterwards is ignored.</p>
   */
  private void applyOwnPosition(
      ScreenContext context,
      boolean isEditorContext,
      float width,
      float height
  ) {
    context.stack().getProvider().getPose(this.pose);
    float scale = this.pose.m00();
    float labyX = this.pose.m30();
    float labyY = this.pose.m31();
    if (scale <= 0.0F) {
      return;
    }

    OpsuchtChatConfig config = this.addon.configuration();
    Window window = Laby.labyAPI().minecraft().minecraftWindow();
    float screenWidth = window.getScaledWidth();
    float screenHeight = window.getScaledHeight();
    float rangeX = Math.max(0.0F, screenWidth - width * scale);
    float rangeY = Math.max(0.0F, screenHeight - height * scale);

    if (isEditorContext) {
      boolean pressed = MouseButton.LEFT.isPressed();
      boolean moved = this.labyPoseKnown
          && (Math.abs(labyX - this.lastLabyX) > 0.01F || Math.abs(labyY - this.lastLabyY) > 0.01F);
      if (!pressed) {
        if (this.draggedByLaby) {
          // Dropped: put LabyMod's own box where the chat is drawn, so it can be grabbed there.
          float dropX = config.chatPositionX().get() * rangeX;
          float dropY = config.chatPositionY().get() * rangeY;
          Laby.labyAPI().minecraft().executeNextTick(() -> this.syncLabyPosition(dropX, dropY));
        }
        this.draggedByLaby = false;
      } else if (moved) {
        this.draggedByLaby = true;
      }
      this.lastLabyX = labyX;
      this.lastLabyY = labyY;
      this.labyPoseKnown = true;
      if (this.draggedByLaby) {
        config.chatPositionX().set(fraction(labyX, rangeX));
        config.chatPositionY().set(fraction(labyY, rangeY));
        return;
      }
    } else {
      this.labyPoseKnown = false;
      this.draggedByLaby = false;
    }

    if (config.chatPositionX().get() < 0.0F || config.chatPositionY().get() < 0.0F) {
      // New installation: bottom left like the normal chat, above hotbar, hearts and armour.
      config.chatPositionX().set(fraction(DEFAULT_MARGIN, rangeX));
      config.chatPositionY().set(fraction(screenHeight - height * scale
          - bottomMargin(DEFAULT_MARGIN, width * scale, screenWidth), rangeY));
    } else if (config.chatPositionVersion().get() < RAISED_POSITION_VERSION && !isEditorContext) {
      // Once: a chat near the bottom edge that reaches over the hotbar lies on the hearts; lift it
      // above them. A place higher up stays.
      float oldX = config.chatPositionX().get() * rangeX;
      float oldY = config.chatPositionY().get() * rangeY;
      float margin = bottomMargin(oldX, width * scale, screenWidth);
      float raisedY = screenHeight - height * scale - margin;
      if (oldY > raisedY) {
        config.chatPositionY().set(fraction(raisedY, rangeY));
      }
      config.chatPositionVersion().set(RAISED_POSITION_VERSION);
    }

    float x = config.chatPositionX().get() * rangeX;
    float y = config.chatPositionY().get() * rangeY;
    if (!isEditorContext) {
      // Never on the hearts, armour or hotbar: a chat placed (or grown) down there is drawn just
      // above them. The stored place stays, so it comes back when the chat gets smaller again.
      float margin = bottomMargin(x, width * scale, screenWidth);
      float lowestY = screenHeight - height * scale - margin;
      if (margin == HOTBAR_CLEARANCE && y > lowestY) {
        y = Math.max(0.0F, lowestY);
      }
    }
    context.stack().translate((x - labyX) / scale, (y - labyY) / scale, 0.0F);
  }

  /**
   * Moves the chat to a corner of the screen (quick buttons in the HUD editor). The bottom corners
   * keep room for the hotbar like the normal chat.
   *
   * @param right  right edge instead of left edge
   * @param bottom bottom instead of top
   */
  public void moveToCorner(boolean right, boolean bottom) {
    Window window = Laby.labyAPI().minecraft().minecraftWindow();
    float width = this.screenWidth();
    float height = this.screenHeight();
    float x = right ? window.getScaledWidth() - width - DEFAULT_MARGIN : DEFAULT_MARGIN;
    float y = bottom
        ? window.getScaledHeight() - height - bottomMargin(x, width, window.getScaledWidth())
        : DEFAULT_MARGIN;
    this.moveTo(x, y);
  }

  /**
   * Room to keep below the chat at the bottom of the screen: above hotbar, hearts, hunger and
   * armour if the chat reaches over them, otherwise like the normal chat.
   *
   * @param x           left edge of the chat on the screen
   * @param width       width of the chat on the screen
   * @param screenWidth width of the screen
   */
  private static float bottomMargin(float x, float width, float screenWidth) {
    float center = screenWidth / 2.0F;
    boolean overHotbar = x < center + HOTBAR_HALF_WIDTH && x + width > center - HOTBAR_HALF_WIDTH;
    return overHotbar ? HOTBAR_CLEARANCE : DEFAULT_BOTTOM_MARGIN;
  }

  /**
   * The height of the chat in HUD units (without scale), the same value LabyMod's resize handle
   * changes.
   */
  public float chatHeight() {
    return this.getHeight();
  }

  public void setChatHeight(float height) {
    ChatWidgetConfig config = this.getConfig();
    float clamped = config == null
        ? height
        : Math.max(config.getMinHeight(), Math.min(config.getMaxHeight(), height));
    this.setSize(this.getWidth(), clamped);
    if (config != null) {
      config.height().set(clamped);
    }
  }

  /**
   * The width of the chat in HUD units (without scale), the same value LabyMod's resize handle
   * changes.
   */
  public float chatWidth() {
    return this.getWidth();
  }

  public void setChatWidth(float width) {
    ChatWidgetConfig config = this.getConfig();
    float clamped = config == null
        ? width
        : Math.max(config.getMinWidth(), Math.min(config.getMaxWidth(), width));
    this.setSize(clamped, this.getHeight());
    if (config != null) {
      config.width().set(clamped);
    }
  }

  private static float fraction(float position, float range) {
    return range <= 0.0F ? 0.0F : Math.max(0.0F, Math.min(1.0F, position / range));
  }

  private void renderContent(
      ScreenContext context,
      boolean isEditorContext,
      float width,
      float height
  ) {
    ScreenCanvas canvas = context.canvas();
    OpsuchtChatConfig config = this.addon.configuration();
    TabManager tabManager = this.addon.tabManager();
    ChatInputActivity inputActivity = isEditorContext ? null : this.addon.chatInput();
    ChatInput input = inputActivity == null ? null : inputActivity.input();

    this.chatOpen = !isEditorContext && (input != null || isChatScreenOpen());
    if (!this.chatOpen) {
      this.popup = PopupType.NONE;
    }

    this.radius = config.roundedCorners().get()
        ? Math.max(1, Math.min(10, config.cornerRadius().get())) : 0.0F;
    int fadeSeconds = config.fadeOutSeconds().get();
    boolean fadeMode = !isEditorContext && !this.chatOpen && !this.addon.isHudEditorOpen()
        && fadeSeconds > 0;

    this.rememberTransform(context, width, height);
    this.messagesBottom = input == null ? height : height - INPUT_HEIGHT;
    this.drawnLines.clear();
    this.drawnEntries.clear();

    ChatTab active = tabManager.activeTab();
    int background = (Math.round(config.backgroundOpacity().get() * 2.55F) << 24) | BACKGROUND_RGB;
    if (!fadeMode) {
      this.roundedRect(canvas, 0.0F, TAB_HEIGHT, width, height - TAB_HEIGHT, background,
          0.0F, 0.0F, this.radius, this.radius);
    }

    canvas.pushClipShape(ClipShape.rect(0.0F, TAB_HEIGHT, width, this.messagesBottom - TAB_HEIGHT));
    if (isEditorContext) {
      this.renderSampleMessages(canvas, config, width);
    } else if (active != null) {
      this.renderMessages(canvas, config, active, width, fadeMode ? fadeSeconds : 0);
    }
    canvas.popClipShape();

    // The tab bar goes on top of the messages.
    if (!fadeMode) {
      this.renderTabBar(canvas, tabManager, config, width, background);
    }

    if (input != null) {
      int color = active == null ? TabTemplate.ALL.getDefaultColor() | 0xFF000000 : active.color();
      this.renderInput(canvas, input, width, height, color, tabManager, active,
          inputActivity.showsMissingName());
      if (!input.suggestions().isEmpty()) {
        this.renderSuggestions(canvas, input);
      }
    }

    if (this.popup != PopupType.NONE) {
      this.renderPopup(canvas, tabManager, config);
    } else if (this.chatOpen) {
      this.renderHoverTooltip(context);
    }
  }

  private void rememberTransform(ScreenContext context, float width, float height) {
    context.stack().getProvider().getPose(this.pose);
    this.scaleX = this.pose.m00();
    this.scaleY = this.pose.m11();
    this.offsetX = this.pose.m30();
    this.offsetY = this.pose.m31();
    this.drawnWidth = width;
    this.drawnHeight = height;
    this.lastRenderMillis = System.currentTimeMillis();
  }

  // ---------------------------------------------------------------------------------------------
  // Tab bar
  // ---------------------------------------------------------------------------------------------

  private void renderTabBar(
      ScreenCanvas canvas,
      TabManager tabManager,
      OpsuchtChatConfig config,
      float width,
      int background
  ) {
    List<ChatTab> tabs = tabManager.visibleTabs();
    ChatTab active = tabManager.activeTab();
    boolean showUnread = config.unreadIndicator().get();
    float lineHeight = canvas.getLineHeight();
    float textY = (TAB_HEIGHT - lineHeight) / 2.0F + 1.0F;

    this.drawnTabs.clear();
    this.ensureTabCapacity(tabs.size());

    // Natural width of every tab: name, padding and unread counter.
    float tabsTotal = 0.0F;
    for (int i = 0; i < tabs.size(); i++) {
      ChatTab tab = tabs.get(i);
      float extra = TAB_PADDING * 2.0F;
      if (showUnread && tab != active && tab.unreadCount() > 0) {
        extra += canvas.getTextWidth(tab.unreadText()) * 0.75F + 6.0F;
      }
      this.tabExtra[i] = extra;
      this.tabWidth[i] = canvas.getTextWidth(tab.label()) + extra;
      tabsTotal += this.tabWidth[i] + 1.0F;
    }

    // The clock is the first thing to go when there is not enough room; the gear always stays.
    float clockWidth = 0.0F;
    Component clock = null;
    if (config.showClock().get()) {
      Component label = this.clockLabel();
      float labelWidth = canvas.getTextWidth(label) + TAB_PADDING * 2.0F;
      if (tabsTotal + PLUS_WIDTH + GEAR_WIDTH + labelWidth <= width) {
        clock = label;
        clockWidth = labelWidth;
      }
    }

    // "+" follows the last tab; gear and clock stay on the right.
    this.gearStart = Math.max(0.0F, width - GEAR_WIDTH - clockWidth);
    float tabsLimit = Math.max(0.0F, this.gearStart - PLUS_WIDTH);
    float maxTabWidth = tabsTotal > tabsLimit
        ? this.maxTabWidth(canvas, tabs.size(), tabsLimit)
        : Float.MAX_VALUE;

    canvas.pushClipShape(ClipShape.rect(0.0F, 0.0F, tabsLimit, TAB_HEIGHT));
    float x = 0.0F;
    for (int i = 0; i < tabs.size() && x < tabsLimit; i++) {
      ChatTab tab = tabs.get(i);
      boolean isActive = tab == active;
      Component label = tab.label();
      float tabWidth = this.tabWidth[i];
      if (tabWidth > maxTabWidth) {
        // Not enough room: shorten the name with "…" instead of letting the tabs overlap.
        label = this.shortenedLabel(canvas, tab, maxTabWidth - this.tabExtra[i]);
        tabWidth = maxTabWidth;
      }
      if (x + tabWidth > tabsLimit + 0.5F) {
        // Even the shortest tabs do not all fit: leave out the rest rather than overlap "+".
        break;
      }
      float labelWidth = canvas.getTextWidth(label);

      String unread = null;
      float badgeWidth = 0.0F;
      if (showUnread && !isActive && tab.unreadCount() > 0) {
        unread = tab.unreadText();
        badgeWidth = canvas.getTextWidth(unread) * 0.75F + 4.0F;
      }

      int color = tab.color();

      this.roundedRect(canvas, x, 0.0F, tabWidth, TAB_HEIGHT,
          isActive ? (0x66000000 | (color & 0xFFFFFF)) : background,
          this.radius, this.radius, 0.0F, 0.0F);
      canvas.submitRelativeRect(x, TAB_HEIGHT - (isActive ? 2.0F : 1.0F), tabWidth,
          isActive ? 2.0F : 1.0F, isActive ? color : (0x80000000 | (color & 0xFFFFFF)));
      canvas.submitComponent(label, x + TAB_PADDING, textY,
          isActive ? TEXT_COLOR : INACTIVE_TEXT_COLOR, TextRenderingOptions.SHADOW);

      if (unread != null) {
        float badgeX = x + TAB_PADDING + labelWidth + 2.0F;
        canvas.submitRelativeRect(badgeX, 2.0F, badgeWidth, TAB_HEIGHT - 5.0F, UNREAD_BADGE_COLOR);
        canvas.submitText(unread, badgeX + 2.0F, 3.5F, TEXT_COLOR, 0.75F,
            TextRenderingOptions.NONE);
      }

      this.tabStart[i] = x;
      this.tabEnd[i] = Math.min(x + tabWidth, tabsLimit);
      this.drawnTabs.add(tab);
      x += tabWidth + 1.0F;
    }
    canvas.popClipShape();
    this.plusStart = Math.min(x, tabsLimit);

    boolean plusActive = this.popup == PopupType.TEMPLATES;
    this.roundedRect(canvas, this.plusStart, 0.0F, PLUS_WIDTH, TAB_HEIGHT,
        plusActive ? 0x66FFFFFF : background, this.radius, this.radius, 0.0F, 0.0F);
    canvas.submitComponent(PLUS, this.plusStart + (PLUS_WIDTH - canvas.getTextWidth(PLUS)) / 2.0F,
        textY, TEXT_COLOR, TextRenderingOptions.SHADOW);

    float gearX = this.gearStart;
    this.roundedRect(canvas, gearX, 0.0F, GEAR_WIDTH, TAB_HEIGHT, background,
        this.radius, this.radius, 0.0F, 0.0F);
    canvas.submitIcon(IconsCommon.GEAR, gearX + (GEAR_WIDTH - GEAR_SIZE) / 2.0F,
        (TAB_HEIGHT - GEAR_SIZE) / 2.0F, GEAR_SIZE, GEAR_SIZE);

    if (clock != null) {
      float clockX = gearX + GEAR_WIDTH;
      this.roundedRect(canvas, clockX, 0.0F, clockWidth, TAB_HEIGHT, background,
          this.radius, this.radius, 0.0F, 0.0F);
      canvas.submitComponent(clock, clockX + TAB_PADDING, textY, INACTIVE_TEXT_COLOR,
          TextRenderingOptions.SHADOW);
    }
  }

  /**
   * The clock label, e.g. "00:44 Uhr", rebuilt only when the minute changes.
   */
  private Component clockLabel() {
    LocalTime now = LocalTime.now();
    int minute = now.getHour() * 60 + now.getMinute();
    if (minute != this.clockMinute || this.clockLabel == null) {
      this.clockMinute = minute;
      this.clockLabel = Component.translatable(
          "opsuchtchat.chat.clock",
          Component.text(CLOCK_FORMAT.format(now))
      );
    }
    return this.clockLabel;
  }

  private void ensureTabCapacity(int size) {
    if (this.tabStart.length < size) {
      this.tabStart = new float[size];
      this.tabEnd = new float[size];
    }
    if (this.tabWidth.length < size) {
      this.tabWidth = new float[size];
      this.tabExtra = new float[size];
    }
  }

  /**
   * The widest a tab may be so that all tabs fit into {@code limit}: narrow tabs keep their width,
   * the wide ones share the rest equally. Never less than the room for "…".
   */
  private float maxTabWidth(ScreenCanvas canvas, int count, float limit) {
    float available = limit - count;
    float max = available / Math.max(1, count);
    for (int round = 0; round < count; round++) {
      float narrowTotal = 0.0F;
      int wideCount = 0;
      for (int i = 0; i < count; i++) {
        if (this.tabWidth[i] <= max) {
          narrowTotal += this.tabWidth[i];
        } else {
          wideCount++;
        }
      }
      if (wideCount == 0) {
        break;
      }
      float next = (available - narrowTotal) / wideCount;
      if (next <= max) {
        break;
      }
      max = next;
    }
    return Math.max(max, TAB_PADDING * 2.0F + canvas.getTextWidth(ELLIPSIS));
  }

  /**
   * The tab name cut so that it fits into {@code room} pixels, with "…" at the end.
   */
  private Component shortenedLabel(ScreenCanvas canvas, ChatTab tab, float room) {
    String name = tab.name();
    float textRoom = room - canvas.getTextWidth(ELLIPSIS);
    int length = 0;
    while (length < name.length()
        && canvas.getTextWidth(name.substring(0, length + 1)) <= textRoom) {
      length++;
    }
    return tab.shortLabel(length);
  }

  // ---------------------------------------------------------------------------------------------
  // Messages
  // ---------------------------------------------------------------------------------------------

  private void renderMessages(
      ScreenCanvas canvas,
      OpsuchtChatConfig config,
      ChatTab tab,
      float width,
      int fadeSeconds
  ) {
    MessageBuffer messages = tab.messages();
    long now = System.currentTimeMillis();
    long fadeMillis = fadeSeconds * 1000L;
    float y = this.messagesBottom - MESSAGE_BOTTOM_PADDING;

    for (int i = tab.scrollOffset(); i < messages.size(); i++) {
      ChatEntry entry = messages.getNewest(i);
      if (entry == null) {
        break;
      }

      int alpha = 255;
      if (fadeMillis > 0) {
        long age = now - entry.timestamp();
        if (age >= fadeMillis) {
          break;
        }
        long remaining = fadeMillis - age;
        if (remaining < FADE_DURATION_MILLIS) {
          alpha = (int) (255 * remaining / FADE_DURATION_MILLIS);
        }
      }

      y = this.renderEntry(canvas, config, entry, width, y, alpha);
      if (y < TAB_HEIGHT) {
        break;
      }
    }
  }

  private void renderSampleMessages(ScreenCanvas canvas, OpsuchtChatConfig config, float width) {
    if (this.sampleEntries.isEmpty()) {
      long now = System.currentTimeMillis();
      for (int i = 1; i <= 4; i++) {
        this.sampleEntries.add(new ChatEntry(
            Component.translatable("opsuchtchat.hudWidget.opsucht_chat.sample" + i), "", now));
      }
    }

    float y = this.messagesBottom - MESSAGE_BOTTOM_PADDING;
    for (int i = this.sampleEntries.size() - 1; i >= 0 && y >= TAB_HEIGHT; i--) {
      y = this.renderEntry(canvas, config, this.sampleEntries.get(i), width, y, 255);
    }
  }

  /**
   * Draws one message with its bottom edge at {@code bottom} and remembers its lines for clicks
   * and hover texts.
   *
   * @return the y position above the message, including the message spacing
   */
  private float renderEntry(
      ScreenCanvas canvas,
      OpsuchtChatConfig config,
      ChatEntry entry,
      float width,
      float bottom,
      int alpha
  ) {
    boolean timestamps = config.showTimestamps().get();
    float wrapWidth = Math.max(10.0F, width - TEXT_PADDING * 2.0F);
    ComponentRenderer renderer = Laby.references().componentRenderer();
    RealNames realNames = this.addon.tabManager().realNames();
    boolean showRealNames = config.showRealNames().get() && !realNames.isEmpty();
    // Learned real names change the text: wrap again when they or the switch change.
    int revision = renderer.textRevision()
        + (showRealNames ? 1_000_003 * (realNames.revision() + 1) : 0);

    List<Component> lines = entry.getWrappedLines(wrapWidth, timestamps, revision);
    if (lines == null) {
      Component display = entry.displayComponent(timestamps);
      if (showRealNames) {
        display = RealNameDecorator.decorate(display, realNames::realName);
      }
      if (config.hideEmptyArrowLines().get()) {
        // Frame lines ("»") are left out before wrapping: the message's own lines (split at line
        // breaks only), without frame lines, joined again and wrapped once as a whole. So the
        // moved time never makes a line too wide and no word ends up on a line of its own.
        List<Component> own = renderer.split(display, UNWRAPPED_WIDTH);
        List<Component> kept = LineFitter.withoutFrameLines(own, timestamps,
            line -> PlainTextComponentSerializer.plainText().serialize(line),
            (time, line) -> Component.empty()
                .append(Component.text(time, NamedTextColor.GRAY))
                .append(line));
        if (kept != own) {
          display = joinLines(kept);
        }
      }
      lines = renderer.split(display, wrapWidth);
      entry.setWrappedLines(lines, wrapWidth, timestamps, revision);
    }

    float lineHeight = canvas.getLineHeight();
    float top = bottom - lines.size() * lineHeight;
    int color = (Math.max(4, alpha) << 24) | 0xFFFFFF;
    for (int i = 0; i < lines.size(); i++) {
      float lineY = top + i * lineHeight;
      // Only whole lines: text is not always cut by the clip, and a cut line would reach into the
      // tab bar.
      if (lineY < TAB_HEIGHT) {
        continue;
      }
      Component line = lines.get(i);
      canvas.submitComponent(line, TEXT_PADDING, lineY, color, TextRenderingOptions.SHADOW);
      this.rememberLine(entry, line, lineY);
    }

    return top - config.messageSpacing().get();
  }

  /**
   * The lines joined with line breaks into one message again, for wrapping as a whole.
   */
  private static Component joinLines(List<Component> lines) {
    Component joined = Component.empty();
    for (int i = 0; i < lines.size(); i++) {
      if (i > 0) {
        joined.append(Component.text("\n"));
      }
      joined.append(lines.get(i));
    }
    return joined;
  }

  private void rememberLine(ChatEntry entry, Component line, float y) {
    int index = this.drawnLines.size();
    if (index >= this.drawnLineY.length) {
      float[] grown = new float[this.drawnLineY.length * 2];
      System.arraycopy(this.drawnLineY, 0, grown, 0, this.drawnLineY.length);
      this.drawnLineY = grown;
    }
    this.drawnLines.add(line);
    this.drawnEntries.add(entry);
    this.drawnLineY[index] = y;
  }

  /**
   * The style of the message text at widget coordinates, or {@code null} if there is no message
   * text there.
   */
  private Style styleAt(float x, float y) {
    if (x < 0.0F || x >= this.drawnWidth || y < TAB_HEIGHT || y >= this.messagesBottom) {
      return null;
    }
    float lineHeight = Laby.references().componentRenderer().height();
    for (int i = 0; i < this.drawnLines.size(); i++) {
      float lineY = this.drawnLineY[i];
      if (y >= lineY && y < lineY + lineHeight) {
        return this.styleLocator.find(this.drawnLines.get(i), x - TEXT_PADDING);
      }
    }
    return null;
  }

  /**
   * The message at widget coordinates, or {@code null} if there is no message there.
   */
  private ChatEntry entryAt(float x, float y) {
    if (x < 0.0F || x >= this.drawnWidth || y < TAB_HEIGHT || y >= this.messagesBottom) {
      return null;
    }
    float lineHeight = Laby.references().componentRenderer().height();
    for (int i = 0; i < this.drawnEntries.size(); i++) {
      float lineY = this.drawnLineY[i];
      if (y >= lineY && y < lineY + lineHeight) {
        return this.drawnEntries.get(i);
      }
    }
    return null;
  }

  /**
   * A click on a private message ("[Name -> Mir]" or "[Du -> Name]") puts its player as the first
   * word into the input line, followed by a space and the cursor: "Name " in a tab that sends with
   * "/msg ", "/msg Name " elsewhere. A message already typed is kept. Sends nothing.
   */
  private void selectPrivatePartner(ChatEntry entry, ChatInputActivity inputActivity) {
    String partner = entry == null ? null : ChatText.privateMessagePartner(entry.matchText());
    if (partner == null) {
      return;
    }
    TabManager tabManager = this.addon.tabManager();
    tabManager.rememberPlayerName(partner);
    String head = (tabManager.needsPlayerName(tabManager.activeTab(), "") ? "" : "/msg ")
        + partner + " ";
    if (inputActivity == null) {
      Laby.labyAPI().minecraft().openChat(head);
      return;
    }
    ChatInput input = inputActivity.input();
    input.setText(ChatText.replaceRecipient(head, input.text(), head.startsWith("/")));
    input.setCursor(head.length(), false);
  }

  private void renderHoverTooltip(ScreenContext context) {
    ScreenCanvas canvas = context.canvas();
    MutableMouse mouse = Laby.labyAPI().minecraft().mouse();
    float x = this.toLocalX(mouse.getXDouble());
    float y = this.toLocalY(mouse.getYDouble());
    Style style = this.styleAt(x, y);
    if (style == null) {
      return;
    }
    HoverEvent<?> hover = style.getHoverEvent();
    boolean preview = this.addon.configuration().itemPreview().get();
    // Minecraft's own hover first: LabyMod may not hand item hovers on at all.
    ItemStack bridged = preview ? this.bridgeItem(style) : null;
    this.logHover(style, hover, bridged);
    if (bridged != null
        || preview && hover != null && HoverEvent.Action.SHOW_ITEM.equals(hover.action())) {
      // "[item]" in the chat: the item like in the inventory, with its icon.
      Object source = bridged != null ? bridged : hover.value();
      boolean advanced = this.advancedTooltips();
      if (source != this.tooltipSource || advanced != this.tooltipAdvanced) {
        this.tooltipSource = source;
        this.tooltipAdvanced = advanced;
        this.tooltipItem = bridged != null ? bridged : typeItem(source);
        this.setTooltipLines(this.tooltipItem == null
            ? new ArrayList<>() : this.tooltipItem.getTooltipLines(advanced));
      }
      if (this.tooltipItem == null || this.tooltipLines.isEmpty()) {
        return;
      }
    } else if (hover != null && HoverEvent.Action.SHOW_TEXT.equals(hover.action())
        && hover.value() instanceof Component text) {
      if (text != this.tooltipSource) {
        ComponentRenderer renderer = Laby.references().componentRenderer();
        this.tooltipSource = text;
        this.tooltipItem = null;
        this.setTooltipLines(renderer.split(text, TOOLTIP_MAX_WIDTH));
      }
    } else {
      return;
    }

    // Drawn in screen coordinates at the normal GUI size, like Minecraft's own tooltips, so a
    // small chat scale does not make it small too, and always fully on the screen.
    Window window = Laby.labyAPI().minecraft().minecraftWindow();
    float screenWidth = window.getScaledWidth();
    float screenHeight = window.getScaledHeight();
    float mouseX = (float) mouse.getXDouble();
    float mouseY = (float) mouse.getYDouble();
    float lineHeight = canvas.getLineHeight();
    float iconSpace = this.tooltipItem == null ? 0.0F : ITEM_ICON_SPACE;
    float padding = TOOLTIP_PADDING;
    float boxWidth = this.tooltipWidth + padding * 2.0F + iconSpace;
    float boxHeight = Math.max(this.tooltipLines.size() * lineHeight, iconSpace) + padding * 2.0F;
    float boxX = mouseX + 12.0F;
    if (boxX + boxWidth > screenWidth - 2.0F) {
      boxX = mouseX - 12.0F - boxWidth;
    }
    boxX = Math.max(2.0F, boxX);
    float boxY = mouseY - 12.0F;
    if (boxY + boxHeight > screenHeight - 2.0F) {
      boxY = screenHeight - 2.0F - boxHeight;
    }
    boxY = Math.max(2.0F, boxY);

    Stack stack = context.stack();
    stack.push();
    try {
      if (this.scaleX != 0.0F && this.scaleY != 0.0F) {
        stack.scale(1.0F / this.scaleX, 1.0F / this.scaleY, 1.0F);
        stack.translate(-this.offsetX, -this.offsetY, 0.0F);
      }
      int border = this.tooltipItem == null ? MENU_BORDER : TOOLTIP_ITEM_BORDER;
      canvas.submitRelativeRect(boxX - 1.0F, boxY - 1.0F, boxWidth + 2.0F, boxHeight + 2.0F,
          border);
      canvas.submitRelativeRect(boxX, boxY, boxWidth, boxHeight, TOOLTIP_BACKGROUND);
      if (iconSpace > 0.0F) {
        canvas.submitItem(this.tooltipItem, Math.round(boxX + padding),
            Math.round(boxY + padding));
      }
      for (int i = 0; i < this.tooltipLines.size(); i++) {
        canvas.submitComponent(this.tooltipLines.get(i), boxX + padding + iconSpace,
            boxY + padding + 1.0F + i * lineHeight, TEXT_COLOR, TextRenderingOptions.SHADOW);
      }
    } finally {
      stack.pop();
    }
  }

  private void setTooltipLines(List<Component> lines) {
    ComponentRenderer renderer = Laby.references().componentRenderer();
    this.tooltipLines = lines;
    this.tooltipWidth = 0.0F;
    for (Component line : lines) {
      this.tooltipWidth = Math.max(this.tooltipWidth, renderer.width(line));
    }
  }

  private boolean advancedTooltips() {
    ItemHoverBridge bridge = this.addon.itemHoverBridge();
    if (bridge == null) {
      return false;
    }
    try {
      return bridge.advancedTooltips();
    } catch (RuntimeException | LinkageError exception) {
      this.addon.disableItemHover(exception);
      return false;
    }
  }

  /**
   * The full item of an item hover (enchantments, lore, signature, stats) from the
   * version-dependent module; without it only the item type.
   */
  private ItemStack bridgeItem(Style style) {
    ItemHoverBridge bridge = this.addon.itemHoverBridge();
    if (bridge == null) {
      return null;
    }
    try {
      return bridge.hoverItem(style);
    } catch (RuntimeException | LinkageError exception) {
      this.addon.disableItemHover(exception);
      return null;
    }
  }

  /** Only the item type of LabyMod's item hover, if the full item is not known. */
  private static ItemStack typeItem(Object hoverValue) {
    if (hoverValue instanceof Item item && !item.isAir()) {
      return Laby.references().itemStackFactory().create(item.getIdentifier());
    }
    return null;
  }

  /** With the debug log on: what the hovered text part carries, once per change. */
  private void logHover(Style style, HoverEvent<?> hover, ItemStack bridged) {
    if (!this.addon.configuration().debugLog().get()) {
      return;
    }
    String description = "style=" + style.getClass().getName()
        + " hover=" + (hover == null ? "none" : hover.action().getName() + " "
        + (hover.value() == null ? "null" : hover.value().getClass().getName()))
        + " item=" + (bridged == null ? "none" : String.valueOf(bridged.getIdentifier()))
        + " bridge=" + (this.addon.itemHoverBridge() != null);
    if (!description.equals(this.lastHoverDescription)) {
      this.lastHoverDescription = description;
      this.addon.logger().info("Chat hover: " + description);
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Input line
  // ---------------------------------------------------------------------------------------------

  private void renderInput(
      ScreenCanvas canvas,
      ChatInput input,
      float width,
      float height,
      int tabColor,
      TabManager tabManager,
      ChatTab active,
      boolean missingName
  ) {
    float top = height - INPUT_HEIGHT;
    if (this.radius > 0.0F) {
      // Fill and frame in one shape, so the rounded frame has no gaps or doubled pixels.
      canvas.submitRelativeRoundedRect(0.0F, top, width, INPUT_HEIGHT, INPUT_BACKGROUND,
          RoundedData.builder()
              .setLeftTopRadius(0.0F).setRightTopRadius(0.0F)
              .setRightBottomRadius(this.radius).setLeftBottomRadius(this.radius)
              .setBorderThickness(1.0F).setBorderColor(tabColor).build());
    } else {
      canvas.submitRelativeRect(0.0F, top, width, INPUT_HEIGHT, INPUT_BACKGROUND);
      canvas.submitRelativeOutlineRect(0.0F, top, width, INPUT_HEIGHT, 1.0F, tabColor, tabColor);
    }

    float lineHeight = canvas.getLineHeight();
    float textX = INPUT_PADDING;
    float textY = top + (INPUT_HEIGHT - lineHeight) / 2.0F + 1.0F;

    // Preview of the send prefix of the tab (not for commands), so it is clear where it goes.
    String text = input.text();
    String resolved = tabManager.resolveSendPrefix(active, text);
    boolean needsName = tabManager.needsPlayerName(active, text);
    if (!resolved.isEmpty()) {
      // Text is not reliably cut by a clip, so a long prefix is shortened with "…" instead.
      String label = this.prefixFit.fit(canvas, resolved.strip(), width / 2.0F);
      canvas.submitText(label, textX, textY, PLACEHOLDER_COLOR, TextRenderingOptions.SHADOW);
      textX += canvas.getTextWidth(label) + 4.0F;
    }
    if (missingName) {
      // Hint above the input line: "/msg " without a known player needs "Name text".
      canvas.submitComponent(MISSING_NAME, INPUT_PADDING, top - lineHeight - 1.0F,
          PREFIX_MISSING_COLOR, TextRenderingOptions.SHADOW);
    }
    this.inputTextStart = textX;
    float available = width - textX - INPUT_PADDING;
    if (available <= 0.0F) {
      return;
    }

    if (text.isEmpty()) {
      // The hint text is left out if it does not fit next to the prefix.
      String placeholder = I18n.translate(needsName ? NAME_PLACEHOLDER_KEY : PLACEHOLDER_KEY);
      String fitted = this.placeholderFit.fit(canvas, placeholder, available - 2.0F);
      if (fitted.length() >= MIN_PLACEHOLDER_LENGTH) {
        canvas.submitText(fitted, textX + 2.0F, textY, PLACEHOLDER_COLOR,
            TextRenderingOptions.SHADOW);
      }
      this.renderCursor(canvas, input, textX, textY, lineHeight);
      return;
    }

    float[] offsets = this.measureInput(canvas, text);

    // "/r": grey "an Name" on the right, the player the reply goes to. Left out while the text
    // would run into it.
    String partner = tabManager.lastPrivatePartner();
    if (partner != null && ChatText.isReplyCommand(text)) {
      String target = I18n.translate(REPLY_TARGET_KEY, partner);
      float targetWidth = canvas.getTextWidth(target);
      if (offsets[text.length()] + targetWidth + 8.0F <= available) {
        canvas.submitText(target, width - INPUT_PADDING - targetWidth, textY, PLACEHOLDER_COLOR,
            TextRenderingOptions.SHADOW);
      }
    }

    // Scroll horizontally so the cursor stays visible.
    int cursor = input.cursor();
    int scroll = Math.min(input.scroll(), cursor);
    while (scroll < cursor && offsets[cursor] - offsets[scroll] > available) {
      scroll++;
    }
    input.setScroll(scroll);
    int end = scroll;
    while (end < text.length() && offsets[end + 1] - offsets[scroll] <= available) {
      end++;
    }
    float base = offsets[scroll];

    if (input.hasSelection()) {
      int from = Math.max(scroll, input.selectionStart());
      int to = Math.min(end, input.selectionEnd());
      if (to > from) {
        canvas.submitRelativeRect(textX + offsets[from] - base, textY - 1.0F,
            offsets[to] - offsets[from], lineHeight, SELECTION_COLOR);
      }
    }

    canvas.submitText(text.substring(scroll, end), textX, textY, TEXT_COLOR,
        TextRenderingOptions.SHADOW);
    this.renderCursor(canvas, input, textX + offsets[cursor] - base, textY, lineHeight);
  }

  /**
   * A text shortened with "…" to a width, remembered for the last text and width.
   */
  private static final class FittedText {

    private String source;
    private float width = -1.0F;
    private String result = "";

    String fit(ScreenCanvas canvas, String text, float maxWidth) {
      if (text.equals(this.source) && maxWidth == this.width) {
        return this.result;
      }
      this.source = text;
      this.width = maxWidth;
      String fitted = text;
      if (canvas.getTextWidth(text) > maxWidth) {
        int length = text.length();
        while (length > 0
            && canvas.getTextWidth(text.substring(0, length).stripTrailing() + ELLIPSIS)
            > maxWidth) {
          length--;
        }
        fitted = length == 0 ? "" : text.substring(0, length).stripTrailing() + ELLIPSIS;
      }
      this.result = fitted;
      return fitted;
    }
  }

  private void renderCursor(
      ScreenCanvas canvas,
      ChatInput input,
      float x,
      float textY,
      float lineHeight
  ) {
    long sinceEdit = System.currentTimeMillis() - input.lastEditMillis();
    if ((sinceEdit / CURSOR_BLINK_MILLIS) % 2L == 0L) {
      canvas.submitRelativeRect(x, textY - 1.0F, 1.0F, lineHeight, TEXT_COLOR);
    }
  }

  /**
   * The x offset before every character of the text, measured once per text.
   */
  private float[] measureInput(ScreenCanvas canvas, String text) {
    if (!text.equals(this.measuredInput)) {
      this.measuredInput = text;
      if (this.inputOffsets.length < text.length() + 1) {
        this.inputOffsets = new float[text.length() + 1];
      }
      // Measured as whole prefixes, the way the text is drawn: single characters (above all
      // spaces) can be a little wider or narrower alone, which added up and moved the cursor away
      // from the letters. A prefix ending in a space gets a mark behind it, so the space counts.
      float mark = canvas.getTextWidth(".");
      this.inputOffsets[0] = 0.0F;
      for (int i = 0; i < text.length(); i++) {
        String prefix = text.substring(0, i + 1);
        this.inputOffsets[i + 1] = Character.isWhitespace(text.charAt(i))
            ? canvas.getTextWidth(prefix + ".") - mark
            : canvas.getTextWidth(prefix);
      }
    }
    return this.inputOffsets;
  }

  private void renderSuggestions(ScreenCanvas canvas, ChatInput input) {
    List<String> suggestions = input.suggestions();
    int selected = input.suggestionIndex();
    // Ten entries like the Minecraft chat; in a low chat the list reaches over the tab bar and above
    // the chat, but never past the top of the screen.
    float screenTop = this.scaleY > 0.0F ? -this.offsetY / this.scaleY + 1.0F : TAB_HEIGHT;
    int fitting = (int) ((this.messagesBottom - screenTop - 3.0F) / MENU_ITEM_HEIGHT);
    int count = Math.max(1, Math.min(Math.min(ChatInput.VISIBLE_SUGGESTIONS, fitting),
        suggestions.size()));
    int first = Math.max(0, Math.min(input.suggestionScroll(), suggestions.size() - count));
    if (selected >= first + count) {
      first = selected - count + 1;
    }

    if (this.suggestionWidthVersion != input.suggestionsVersion()) {
      // The width of the widest entry, so the list keeps its size while scrolling.
      float widest = 0.0F;
      for (String suggestion : suggestions) {
        widest = Math.max(widest, canvas.getTextWidth(suggestion));
      }
      this.suggestionTextWidth = widest;
      this.suggestionWidthVersion = input.suggestionsVersion();
    }
    float width = Math.min(this.suggestionTextWidth + MENU_PADDING * 2.0F,
        Math.max(20.0F, this.drawnWidth - 2.0F));
    float height = count * MENU_ITEM_HEIGHT + 2.0F;
    float x = 0.0F;
    float y = Math.max(screenTop, this.messagesBottom - height - 1.0F);

    this.suggestionX = x + 1.0F;
    this.suggestionY = y + 1.0F;
    this.suggestionWidth = width;
    this.suggestionFirst = first;
    this.suggestionCount = count;

    this.menuBox(canvas, x, y - 1.0F, width + 2.0F, height + 2.0F);
    for (int i = 0; i < count; i++) {
      int index = first + i;
      float itemY = y + 1.0F + i * MENU_ITEM_HEIGHT;
      if (index == selected) {
        canvas.submitRelativeRect(x + 1.0F, itemY, width, MENU_ITEM_HEIGHT,
            SELECTED_ITEM_BACKGROUND);
      }
      canvas.submitText(suggestions.get(index), x + 1.0F + MENU_PADDING, itemY + 1.5F,
          index == selected ? TEXT_COLOR : INACTIVE_TEXT_COLOR, TextRenderingOptions.SHADOW);
    }

  }

  // ---------------------------------------------------------------------------------------------
  // Rounded corners
  // ---------------------------------------------------------------------------------------------

  /**
   * A filled rectangle with the given corner radii (left top, right top, right bottom, left
   * bottom); a plain rectangle while rounded corners are off. Radii never exceed half the size.
   */
  private void roundedRect(ScreenCanvas canvas, float x, float y, float width, float height,
      int color, float leftTop, float rightTop, float rightBottom, float leftBottom) {
    if (this.radius <= 0.0F || width <= 0.0F || height <= 0.0F) {
      canvas.submitRelativeRect(x, y, width, height, color);
      return;
    }
    float max = Math.min(width, height) / 2.0F;
    canvas.submitRelativeRoundedRect(x, y, width, height, color, RoundedData.builder()
        .setLeftTopRadius(Math.min(leftTop, max))
        .setRightTopRadius(Math.min(rightTop, max))
        .setRightBottomRadius(Math.min(rightBottom, max))
        .setLeftBottomRadius(Math.min(leftBottom, max))
        .build());
  }

  /**
   * A menu box (suggestion list, popups) with its 1 pixel frame, rounded on all corners while
   * rounded corners are on.
   */
  private void menuBox(ScreenCanvas canvas, float x, float y, float width, float height) {
    if (this.radius <= 0.0F) {
      canvas.submitRelativeRect(x, y, width, height, MENU_BORDER);
      canvas.submitRelativeRect(x + 1.0F, y + 1.0F, width - 2.0F, height - 2.0F,
          MENU_BACKGROUND);
      return;
    }
    float corner = Math.min(this.radius, Math.min(width, height) / 2.0F);
    canvas.submitRelativeRoundedRect(x, y, width, height, MENU_BACKGROUND, RoundedData.builder()
        .setRadius(corner).setBorderThickness(1.0F).setBorderColor(MENU_BORDER).build());
  }

  // ---------------------------------------------------------------------------------------------
  // Popups
  // ---------------------------------------------------------------------------------------------

  private void renderPopup(ScreenCanvas canvas, TabManager tabManager, OpsuchtChatConfig config) {
    int count = this.popupItemCount();
    float height = count * MENU_ITEM_HEIGHT + 2.0F;
    this.menuBox(canvas, this.popupX - 1.0F, this.popupY - 1.0F, this.popupWidth + 2.0F,
        height + 2.0F);

    for (int i = 0; i < count; i++) {
      float itemY = this.popupY + 1.0F + i * MENU_ITEM_HEIGHT + 1.5F;
      float itemX = this.popupX + MENU_PADDING;
      if (this.popup == PopupType.TEMPLATES) {
        canvas.submitRelativeRect(this.popupX + 1.0F, itemY + 1.0F, 2.0F, 6.0F,
            0xFF000000 | TEMPLATES[i].getDefaultColor());
        canvas.submitComponent(this.templateLabels[i], itemX + 2.0F, itemY, TEXT_COLOR,
            TextRenderingOptions.SHADOW);
      } else {
        boolean enabled = this.isContextItemEnabled(i, tabManager, config);
        canvas.submitComponent(this.contextLabel(i), itemX, itemY,
            enabled ? TEXT_COLOR : DISABLED_TEXT_COLOR, TextRenderingOptions.SHADOW);
      }
    }
  }

  private int popupItemCount() {
    return this.popup == PopupType.TEMPLATES ? TEMPLATES.length : 3;
  }

  private Component contextLabel(int index) {
    return switch (index) {
      case 0 -> MOVE_LEFT;
      case 1 -> MOVE_RIGHT;
      default -> REMOVE;
    };
  }

  private boolean isContextItemEnabled(int index, TabManager tabManager, OpsuchtChatConfig config) {
    if (this.contextTab == null) {
      return false;
    }
    List<ChatTab> tabs = tabManager.visibleTabs();
    int position = tabs.indexOf(this.contextTab);
    return switch (index) {
      case 0 -> config.allowTabMoving().get() && position > 0;
      case 1 -> config.allowTabMoving().get() && position >= 0 && position < tabs.size() - 1;
      default -> tabManager.canRemove();
    };
  }

  private float popupWidth(Component[] labels, int count) {
    float max = 0.0F;
    for (int i = 0; i < count; i++) {
      max = Math.max(max, Laby.references().componentRenderer().width(labels[i]));
    }
    return max + MENU_PADDING * 2.0F + 2.0F;
  }

  // ---------------------------------------------------------------------------------------------
  // Input (called by InputListener and ChatInputActivity while the chat is open)
  // ---------------------------------------------------------------------------------------------

  /**
   * Whether the widget was drawn very recently with the chat open. A hidden widget is not rendered
   * and therefore stops being interactive after a few frames.
   */
  public boolean isInteractive() {
    return this.chatOpen && System.currentTimeMillis() - this.lastRenderMillis < 250L;
  }

  public float toLocalX(double mouseX) {
    return this.scaleX == 0.0F ? -1.0F : (float) ((mouseX - this.offsetX) / this.scaleX);
  }

  public float toLocalY(double mouseY) {
    return this.scaleY == 0.0F ? -1.0F : (float) ((mouseY - this.offsetY) / this.scaleY);
  }

  private boolean isInsideWidget(float x, float y) {
    return x >= 0.0F && y >= 0.0F && x < this.drawnWidth && y < this.drawnHeight;
  }

  private boolean isInsidePopup(float x, float y) {
    float height = this.popupItemCount() * MENU_ITEM_HEIGHT + 2.0F;
    return x >= this.popupX && x < this.popupX + this.popupWidth
        && y >= this.popupY && y < this.popupY + height;
  }

  /**
   * Handles a mouse click at widget coordinates.
   *
   * @return true if the click hit the widget and must not reach the game
   */
  public boolean mouseClicked(float x, float y, boolean left, boolean right) {
    TabManager tabManager = this.addon.tabManager();
    OpsuchtChatConfig config = this.addon.configuration();

    if (this.popup != PopupType.NONE) {
      if (this.isInsidePopup(x, y)) {
        int index = (int) ((y - this.popupY - 1.0F) / MENU_ITEM_HEIGHT);
        if (left && index >= 0 && index < this.popupItemCount()) {
          this.runPopupItem(index, tabManager, config);
        }
        return true;
      }
      this.popup = PopupType.NONE;
      this.contextTab = null;
      return this.isInsideWidget(x, y);
    }

    // The suggestion list may reach above the chat, so it is checked before the chat's bounds.
    ChatInputActivity suggestionInput = this.addon.chatInput();
    if (suggestionInput != null && !suggestionInput.input().suggestions().isEmpty()
        && x >= this.suggestionX && x < this.suggestionX + this.suggestionWidth
        && y >= this.suggestionY && y < this.suggestionY + this.suggestionCount * MENU_ITEM_HEIGHT) {
      int index = this.suggestionFirst + (int) ((y - this.suggestionY) / MENU_ITEM_HEIGHT);
      if (left) {
        suggestionInput.input().acceptSuggestion(index);
      }
      return true;
    }

    if (!this.isInsideWidget(x, y)) {
      return false;
    }

    if (y < TAB_HEIGHT) {
      if (x >= this.plusStart && x < this.plusStart + PLUS_WIDTH) {
        if (left) {
          this.openTemplatePopup();
        }
        return true;
      }
      if (x >= this.gearStart && x < this.gearStart + GEAR_WIDTH) {
        if (left) {
          this.addon.openHudEditor();
        }
        return true;
      }

      for (int i = 0; i < this.drawnTabs.size(); i++) {
        if (x >= this.tabStart[i] && x < this.tabEnd[i]) {
          ChatTab tab = this.drawnTabs.get(i);
          if (left) {
            tabManager.setActiveTab(tab);
          } else if (right) {
            this.openContextMenu(tab, this.tabStart[i]);
          }
          return true;
        }
      }
      return true;
    }

    ChatInputActivity inputActivity = this.addon.chatInput();
    if (y >= this.messagesBottom) {
      if (left && inputActivity != null) {
        this.placeCursor(inputActivity.input(), x);
      }
      return true;
    }

    if (left) {
      this.selectPrivatePartner(this.entryAt(x, y), inputActivity);
      Style style = this.styleAt(x, y);
      if (style != null) {
        this.handleMessageClick(style, inputActivity);
      }
    }
    return true;
  }

  private void placeCursor(ChatInput input, float x) {
    String text = input.text();
    float[] offsets = this.measuredInput != null && this.measuredInput.equals(text)
        ? this.inputOffsets
        : null;
    if (offsets == null) {
      input.setCursor(text.length(), false);
      return;
    }
    float target = x - this.inputTextStart + offsets[Math.min(input.scroll(), text.length())];
    int position = text.length();
    for (int i = 0; i < text.length(); i++) {
      if (target < (offsets[i] + offsets[i + 1]) / 2.0F) {
        position = i;
        break;
      }
    }
    boolean shift = Key.L_SHIFT.isPressed() || Key.R_SHIFT.isPressed();
    input.setCursor(position, shift);
  }

  /**
   * The player clicked a nick to see the real name ("Klicke, um den echten Namen anzusehen."):
   * the server's answer is read and the real name shown behind the nick from then on. The
   * answer counts as a reply to the player's own action, so it stays visible.
   */
  private void noteRealNameClick(Style style, String value) {
    String nick = RealNames.askedNick(value);
    if (nick == null && mentionsRealName(style)) {
      nick = RealNames.lastName(value);
    }
    if (nick != null) {
      TabManager tabManager = this.addon.tabManager();
      tabManager.messageSent();
      tabManager.realNames().expect(nick, System.currentTimeMillis());
    }
  }

  private static boolean mentionsRealName(Style style) {
    HoverEvent<?> hover = style.getHoverEvent();
    if (hover == null || !(hover.value() instanceof Component text)) {
      return false;
    }
    String plain = PlainTextComponentSerializer.plainText().serialize(text)
        .toLowerCase(java.util.Locale.ROOT);
    return plain.contains("echten namen") || plain.contains("real name");
  }

  /**
   * Runs the click event of the clicked message part, the way the normal chat does. Only ever
   * called for a click of the player.
   */
  private void handleMessageClick(Style style, ChatInputActivity inputActivity) {
    ChatInput input = inputActivity == null ? null : inputActivity.input();
    boolean shift = Key.L_SHIFT.isPressed() || Key.R_SHIFT.isPressed();
    String insertion = style.getInsertion();
    if (shift && insertion != null && input != null) {
      input.insert(insertion);
      return;
    }

    ClickEvent clickEvent = style.getClickEvent();
    if (clickEvent == null || clickEvent.getValue() == null) {
      return;
    }

    ChatExecutor executor = Laby.labyAPI().minecraft().chatExecutor();
    String value = clickEvent.getValue();
    this.noteRealNameClick(style, value);
    switch (clickEvent.action()) {
      case OPEN_URL -> executor.openUrl(value, true);
      case SUGGEST_COMMAND -> {
        if (input != null) {
          input.setText(value);
        } else {
          executor.suggestCommand(value);
        }
      }
      case COPY_TO_CLIPBOARD -> executor.copyToClipboard(value);
      // RUN_COMMAND and the rest: exactly what a click in the normal chat does, including the
      // game's own confirmation where it asks for one.
      default -> executor.performAction(clickEvent);
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Position and size (used by the HUD editor)
  // ---------------------------------------------------------------------------------------------

  /**
   * Whether the widget was drawn in the last few frames, so its screen position is known.
   */
  public boolean wasRenderedRecently() {
    return System.currentTimeMillis() - this.lastRenderMillis < 250L;
  }

  /**
   * Left edge of the widget on the screen, in scaled screen pixels, as drawn in the last frame.
   */
  public float screenX() {
    return this.offsetX;
  }

  /**
   * Top edge of the widget on the screen, in scaled screen pixels, as drawn in the last frame.
   */
  public float screenY() {
    return this.offsetY;
  }

  public float screenWidth() {
    return this.drawnWidth * this.scaleX;
  }

  public float screenHeight() {
    return this.drawnHeight * this.scaleY;
  }

  public boolean containsScreenPoint(double x, double y) {
    return this.wasRenderedRecently()
        && x >= this.offsetX && x < this.offsetX + this.screenWidth()
        && y >= this.offsetY && y < this.offsetY + this.screenHeight();
  }

  /**
   * Moves the chat so its top left corner is at the given screen position (kept on the screen).
   * The position is stored in the addon settings as a share of the free space, so it stays the same
   * after a restart and with another window size.
   *
   * @param x left edge in scaled screen pixels
   * @param y top edge in scaled screen pixels
   */
  public void moveTo(float x, float y) {
    Window window = Laby.labyAPI().minecraft().minecraftWindow();
    // Current size (it may have changed since the last frame, e.g. while resizing).
    float rangeX = Math.max(0.0F, window.getScaledWidth() - this.getWidth() * this.scaleX);
    float rangeY = Math.max(0.0F, window.getScaledHeight() - this.getHeight() * this.scaleY);
    float fractionX = fraction(x, rangeX);
    float fractionY = fraction(y, rangeY);
    OpsuchtChatConfig config = this.addon.configuration();
    config.chatPositionX().set(fractionX);
    config.chatPositionY().set(fractionY);
    // Show it right away, before the next frame.
    this.offsetX = fractionX * rangeX;
    this.offsetY = fractionY * rangeY;
    this.syncLabyPosition(this.offsetX, this.offsetY);
  }

  /**
   * Puts LabyMod's own box of the widget (used by LabyMod's HUD editor for grabbing) at the given
   * top left corner. The drawn position always comes from the addon settings.
   */
  private void syncLabyPosition(float x, float y) {
    ChatWidgetConfig config = this.getConfig();
    if (config == null) {
      return;
    }
    config.setDropzoneId(null);
    config.setAreaIdentifier(RectangleAreaPosition.TOP_LEFT);
    config.setX(x);
    config.setY(y);
    Laby.labyAPI().hudWidgetRegistry().updateHudWidgets("opsuchtchat_position");
  }

  /**
   * The scale of the widget (1 = 100 %), the same value as in LabyMod's HUD editor.
   */
  public float scale() {
    ChatWidgetConfig config = this.getConfig();
    Float scale = config == null ? null : config.scale().get();
    return scale == null ? 1.0F : scale;
  }

  public void setScale(float scale) {
    ChatWidgetConfig config = this.getConfig();
    if (config != null) {
      config.scale().set(scale);
      Laby.labyAPI().hudWidgetRegistry().updateHudWidgets("opsuchtchat_hud_editor");
    }
  }

  /**
   * Scrolls the active tab by a few messages (Page up/down).
   *
   * @param direction 1 = older messages, -1 = newer messages
   */
  public void scrollPage(int direction) {
    ChatTab active = this.addon.tabManager().activeTab();
    if (active != null) {
      active.setScrollOffset(active.scrollOffset() + direction * PAGE_SCROLL);
    }
  }

  /**
   * Scrolls the active tab when the mouse is over the message area.
   *
   * @return true if the scroll was used
   */
  public boolean mouseScrolled(float x, float y, double delta) {
    ChatInputActivity scrolledInput = this.addon.chatInput();
    if (scrolledInput != null && !scrolledInput.input().suggestions().isEmpty()
        && delta != 0.0D
        && x >= this.suggestionX && x < this.suggestionX + this.suggestionWidth
        && y >= this.suggestionY && y < this.suggestionY + this.suggestionCount * MENU_ITEM_HEIGHT) {
      scrolledInput.input().scrollSuggestions(delta > 0.0D ? -1 : 1);
      return true;
    }

    if (!this.isInsideWidget(x, y) || y < TAB_HEIGHT || y >= this.messagesBottom
        || delta == 0.0D) {
      return false;
    }

    ChatTab active = this.addon.tabManager().activeTab();
    if (active != null) {
      active.setScrollOffset(active.scrollOffset() + (delta > 0.0D ? 1 : -1));
    }
    return true;
  }

  private void openTemplatePopup() {
    this.popup = PopupType.TEMPLATES;
    this.contextTab = null;
    this.popupWidth = this.popupWidth(this.templateLabels, this.templateLabels.length) + 2.0F;
    this.popupX = Math.max(0.0F, this.drawnWidth - this.popupWidth - 1.0F);
    this.popupY = TAB_HEIGHT + 1.0F;
  }

  private void openContextMenu(ChatTab tab, float tabX) {
    this.popup = PopupType.CONTEXT;
    this.contextTab = tab;
    Component[] labels = {MOVE_LEFT, MOVE_RIGHT, REMOVE};
    this.popupWidth = this.popupWidth(labels, labels.length);
    this.popupX = Math.max(0.0F, Math.min(tabX, this.drawnWidth - this.popupWidth - 1.0F));
    this.popupY = TAB_HEIGHT + 1.0F;
  }

  private void runPopupItem(int index, TabManager tabManager, OpsuchtChatConfig config) {
    if (this.popup == PopupType.TEMPLATES) {
      tabManager.addTab(TEMPLATES[index]);
    } else if (this.isContextItemEnabled(index, tabManager, config)) {
      switch (index) {
        case 0 -> tabManager.moveTab(this.contextTab, -1);
        case 1 -> tabManager.moveTab(this.contextTab, 1);
        default -> tabManager.removeTab(this.contextTab);
      }
    }
    this.popup = PopupType.NONE;
    this.contextTab = null;
  }

  private static boolean isChatScreenOpen() {
    ScreenWrapper screen = Laby.labyAPI().minecraft().minecraftWindow().currentScreen();
    return screen != null
        && (NamedScreen.CHAT_INPUT.isScreen(screen) || NamedScreen.CHAT_INPUT_IN_BED.isScreen(screen));
  }

  private enum PopupType {
    NONE,
    TEMPLATES,
    CONTEXT
  }

  public static class ChatWidgetConfig extends ResizeableHudWidgetConfig {

    public ChatWidgetConfig() {
      super(100.0F, 320.0F, 1000.0F, 50.0F, 160.0F, 800.0F);
    }
  }
}
