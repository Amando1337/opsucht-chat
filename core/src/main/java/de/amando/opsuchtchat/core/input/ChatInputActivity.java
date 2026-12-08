package de.amando.opsuchtchat.core.input;

import de.amando.opsuchtchat.core.OpsuchtChatAddon;
import de.amando.opsuchtchat.core.chat.ChatText;
import de.amando.opsuchtchat.core.command.CommandSuggestionBridge;
import de.amando.opsuchtchat.core.command.CommandSuggestionList;
import de.amando.opsuchtchat.core.command.ServerSuggestions;
import de.amando.opsuchtchat.core.command.WarpSuggestions;
import de.amando.opsuchtchat.core.tab.ChatTab;
import de.amando.opsuchtchat.core.tab.TabManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.labymod.api.Laby;
import net.labymod.api.client.Minecraft;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.serializer.plain.PlainTextComponentSerializer;
import net.labymod.api.client.gui.screen.Parent;
import net.labymod.api.client.gui.screen.ScreenContext;
import net.labymod.api.client.gui.screen.activity.Activity;
import net.labymod.api.client.gui.screen.activity.AutoActivity;
import net.labymod.api.client.gui.screen.key.InputType;
import net.labymod.api.client.gui.screen.key.Key;
import net.labymod.api.client.network.ClientPacketListener;
import net.labymod.api.client.network.NetworkPlayerInfo;
import net.labymod.api.mojang.GameProfile;

/**
 * Replaces the Minecraft chat input screen while the tab chat is active. The screen itself draws
 * nothing: the input line is drawn at the bottom of the chat widget, which also handles clicks on
 * tabs, "+", messages and the input line, and scrolling. The mouse is free while it is open.
 *
 * <p>Keys: text cursor, Backspace/Delete (with Ctrl: whole word), arrow keys, Home/End, Shift for
 * selecting, Ctrl+A/C/V/X, arrow up/down for the own input history, Tab for completion, Page
 * up/down for scrolling, Enter sends, Esc closes. A text starting with "/" opens the list of the
 * server's commands by itself; arrow up/down or Tab pick one, Enter or a click takes it, Esc
 * closes the list.</p>
 *
 * <p>OPSUCHT rule: a message is only ever sent when the player presses Enter. It goes through
 * {@code ChatExecutor#chat}, the normal way a typed message is sent, so commands work and other
 * addons see it.</p>
 */
@AutoActivity
public class ChatInputActivity extends Activity {

  private final OpsuchtChatAddon addon;
  private final ChatInput input;
  private long missingNameMillis;
  private int suggestionRequest;

  public ChatInputActivity(OpsuchtChatAddon addon, String initialText) {
    super(false);
    this.addon = addon;
    this.input = new ChatInput(
        initialText,
        Laby.labyAPI().minecraft().chatExecutor().getChatHistory()
    );
    if (addon.commandSuggestionBridge() == null) {
      this.input.setCommandSource(ChatInputActivity::commandNames);
    }
    this.input.setEditListener(this::requestCommandSuggestions);
    this.requestCommandSuggestions();
  }

  /**
   * Asks Minecraft's command system for suggestions for the text, like the Minecraft chat does on
   * every key press. Only called after the player edited the text; nothing is sent besides the
   * normal suggestion request Minecraft makes for arguments only the server knows.
   */
  private void requestCommandSuggestions() {
    int request = ++this.suggestionRequest;
    String typed = this.input.text();
    // A tab whose send prefix is a command ("/msg " in MSG) sends "/msg " + the typed text, so
    // the suggestions are asked for that, e.g. the players after "/msg " for the typed "Joh".
    String sendPrefix = "";
    if (!typed.startsWith("/")) {
      TabManager tabs = this.addon.tabManager();
      String resolved = tabs.resolveSendPrefix(tabs.activeTab(), typed);
      if (typed.isEmpty() || resolved == null || !resolved.startsWith("/")) {
        return;
      }
      sendPrefix = resolved;
    }
    int prefixLength = sendPrefix.length();
    String text = sendPrefix + typed;
    int cursor = this.input.cursor() + prefixLength;
    // Warp names from the settings, joined with what the server suggests.
    // Server names after "/navigator ", the same way.
    CommandSuggestionList warpNames = WarpSuggestions.suggest(text, cursor,
        this.addon.configuration().warpNames().get());
    CommandSuggestionList warps = warpNames != null ? warpNames
        : ServerSuggestions.suggest(text, cursor, this.addon.configuration().serverNames().get());
    CommandSuggestionBridge bridge = this.addon.commandSuggestionBridge();
    if (bridge == null) {
      this.showSuggestions(warps, prefixLength);
      return;
    }

    boolean log = this.addon.configuration().debugLog().get();
    CompletableFuture<CommandSuggestionList> future;
    try {
      if (log) {
        this.addon.logger().info("Command suggestions for \"" + text + "\" (cursor " + cursor
            + "): " + bridge.describe(text, cursor));
      }
      future = bridge.suggest(text, cursor);
    } catch (RuntimeException exception) {
      // One odd input (e.g. the cursor in front of the command) must not turn off the server's
      // suggestions for the rest of the game.
      if (log) {
        this.addon.logger().warn("Command suggestions failed for \"" + text + "\"", exception);
      }
      this.showSuggestions(warps, prefixLength);
      return;
    } catch (LinkageError exception) {
      this.useCommandNamesOnly(exception);
      this.showSuggestions(warps, prefixLength);
      return;
    }
    if (future == null) {
      this.showSuggestions(warps, prefixLength);
      return;
    }
    Minecraft minecraft = Laby.labyAPI().minecraft();
    future.whenComplete((suggestions, error) -> minecraft.executeNextTick(() -> {
      if (log) {
        this.logSuggestions(text, suggestions, error);
      }
      // Only the answer for the newest text; the player may have typed on meanwhile.
      if (request == this.suggestionRequest && typed.equals(this.input.text())) {
        this.showSuggestions(WarpSuggestions.merge(error == null ? suggestions : null, warps),
            prefixLength);
      }
    }));
  }

  private void showSuggestions(CommandSuggestionList suggestions, int prefixLength) {
    if (suggestions != null) {
      suggestions = suggestions.withoutPrefix(prefixLength);
    }
    if (suggestions != null) {
      this.input.showCommandSuggestions(suggestions.start(), suggestions.end(),
          suggestions.texts());
    }
  }

  private void logSuggestions(String text, CommandSuggestionList suggestions, Throwable error) {
    if (error != null) {
      this.addon.logger().info("Command suggestions for \"" + text + "\" ended without an answer: "
          + error);
      return;
    }
    List<String> texts = suggestions.texts();
    this.addon.logger().info("Command suggestions for \"" + text + "\": " + texts.size()
        + " entries for characters " + suggestions.start() + "-" + suggestions.end() + ": "
        + String.join(", ", texts.subList(0, Math.min(20, texts.size())))
        + (texts.size() > 20 ? ", ..." : ""));
  }

  private void useCommandNamesOnly(Throwable cause) {
    this.addon.disableCommandSuggestions(cause);
    this.input.setCommandSource(ChatInputActivity::commandNames);
  }

  public ChatInput input() {
    return this.input;
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  /**
   * Falls back to the normal Minecraft chat input instead of crashing the game if LabyMod cannot
   * set up this screen. The own input stays off until the game is restarted.
   */
  @Override
  public void initialize(Parent parent) {
    try {
      super.initialize(parent);
    } catch (RuntimeException exception) {
      this.addon.disableChatInput(exception);
      String text = this.input.text();
      Minecraft minecraft = Laby.labyAPI().minecraft();
      minecraft.executeNextTick(() -> minecraft.openChat(text));
    }
  }

  @Override
  public void onOpenScreen() {
    super.onOpenScreen();
    if (!this.addon.isChatInputFailed()) {
      this.addon.setChatInput(this);
    }
  }

  @Override
  public void onCloseScreen() {
    super.onCloseScreen();
    this.addon.clearChatInput(this);
  }

  @Override
  public void render(ScreenContext context) {
    // Drawn by the chat widget.
  }

  @Override
  public boolean charTyped(Key key, char character) {
    if (character >= ' ' && character != '\u007F') {
      this.input.insert(String.valueOf(character));
      return true;
    }
    return false;
  }

  @Override
  public boolean keyPressed(Key key, InputType type) {
    boolean control = Key.L_CONTROL.isPressed() || Key.R_CONTROL.isPressed();
    boolean shift = Key.L_SHIFT.isPressed() || Key.R_SHIFT.isPressed();
    Minecraft minecraft = Laby.labyAPI().minecraft();

    if (key == Key.ESCAPE) {
      if (!this.input.suggestions().isEmpty()) {
        this.input.clearSuggestions();
      } else {
        this.close();
      }
      return true;
    }

    if (key == Key.ENTER || key == Key.NUMPAD_ENTER) {
      // Like the Minecraft chat: one Enter sends what is in the input line, also while the
      // suggestion list is open. A suggestion picked with the arrows or Tab is already in it.
      this.send();
      return true;
    }

    if (key == Key.TAB) {
      this.input.complete(commandNames(), this.playerNames(), shift);
      return true;
    }

    if (key == Key.BACK) {
      this.input.deleteBackward(control);
    } else if (key == Key.DELETE) {
      this.input.deleteForward(control);
    } else if (key == Key.ARROW_LEFT) {
      this.input.moveCursor(-1, control, shift);
    } else if (key == Key.ARROW_RIGHT) {
      this.input.moveCursor(1, control, shift);
    } else if (key == Key.HOME) {
      this.input.setCursor(0, shift);
    } else if (key == Key.END) {
      this.input.setCursor(Integer.MAX_VALUE, shift);
    } else if (key == Key.ARROW_UP && this.input.moveSuggestion(-1)) {
      return true;
    } else if (key == Key.ARROW_DOWN && this.input.moveSuggestion(1)) {
      return true;
    } else if (key == Key.ARROW_UP) {
      this.input.browseHistory(-1);
    } else if (key == Key.ARROW_DOWN) {
      this.input.browseHistory(1);
    } else if (key == Key.PAGE_UP) {
      this.addon.chatWidget().scrollPage(1);
    } else if (key == Key.PAGE_DOWN) {
      this.addon.chatWidget().scrollPage(-1);
    } else if (control && key == Key.A) {
      this.input.selectAll();
    } else if (control && key == Key.C) {
      if (this.input.hasSelection()) {
        minecraft.setClipboard(this.input.selectedText());
      }
    } else if (control && key == Key.X) {
      if (this.input.hasSelection()) {
        minecraft.setClipboard(this.input.cutSelection());
      }
    } else if (control && key == Key.V) {
      String clipboard = minecraft.getClipboard();
      if (clipboard != null) {
        this.input.insert(clipboard);
      }
    } else {
      // Unknown keys (letters and so on) arrive through charTyped. Keep them away from the game.
      return true;
    }
    return true;
  }

  /**
   * Sends the input, like pressing Enter in the normal chat, and closes the screen. Only called
   * from {@link #keyPressed} when the player presses Enter.
   */
  private void send() {
    String message = this.input.normalizedText();
    if (!message.isEmpty()) {
      TabManager tabManager = this.addon.tabManager();
      ChatTab active = tabManager.activeTab();
      if (tabManager.needsPlayerName(active, message) && !ChatText.hasNameAndMessage(message)) {
        // "/msg " without a known player needs "Name text": send nothing, keep the text and show
        // a hint in the input line until the next edit.
        this.missingNameMillis = System.currentTimeMillis();
        return;
      }
      String full = tabManager.resolveSendPrefix(active, message) + message;
      if (full.length() > ChatInput.MAX_LENGTH) {
        full = full.substring(0, ChatInput.MAX_LENGTH);
      }
      Laby.labyAPI().minecraft().chatExecutor().chat(full, true);
      this.addon.messageSent(full);
      String target = ChatText.privateMessageTarget(full);
      tabManager.setLastPrivatePartner(target);
      tabManager.rememberPlayerName(target);
    }
    // A command may have opened another screen; only close if this one is still shown.
    if (this.isOpen()) {
      this.close();
    }
  }

  /**
   * Whether the last Enter was refused because the player name is missing ("/msg " without a
   * known player and only one word typed). Cleared by the next edit.
   */
  public boolean showsMissingName() {
    return this.missingNameMillis != 0L && this.missingNameMillis >= this.input.lastEditMillis();
  }

  public void close() {
    Laby.labyAPI().minecraft().minecraftWindow().displayScreenRaw(null);
  }

  private static Collection<String> commandNames() {
    ClientPacketListener listener = Laby.labyAPI().minecraft().getClientPacketListener();
    return listener == null ? Collections.emptyList() : listener.getCommandNames();
  }

  /**
   * Names for the tab completion: the players in the tab list (account name, and the name at the
   * end of the shown entry, since a server may list players under other account names) and the
   * players seen in the chat, which also covers players on other servers of the network.
   */
  private Collection<String> playerNames() {
    List<String> names = new ArrayList<>();
    ClientPacketListener listener = Laby.labyAPI().minecraft().getClientPacketListener();
    if (listener != null) {
      for (NetworkPlayerInfo info : listener.getNetworkPlayerInfos()) {
        if (info == null) {
          continue;
        }
        GameProfile profile = info.profile();
        String name = profile == null ? null : profile.getUsername();
        if (ChatText.isPlayerName(name)) {
          names.add(name);
        }
        Component shown = info.displayName();
        String shownName = shown == null
            ? null
            : ChatText.lastPlayerName(PlainTextComponentSerializer.plainText().serialize(shown));
        if (shownName != null) {
          names.add(shownName);
        }
      }
    }
    names.addAll(this.addon.tabManager().knownPlayerNames());
    return names;
  }
}
