package de.amando.opsuchtchat.core.input;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.function.Supplier;

/**
 * Text, cursor, selection, input history and tab completion of the addon's own chat input line.
 * Pure state without rendering or sending; {@code ChatInputActivity} feeds keys into it and the
 * chat widget draws it.
 */
public final class ChatInput {

  /**
   * Same limit as the Minecraft chat input.
   */
  public static final int MAX_LENGTH = 256;

  private static final int MAX_SUGGESTIONS = 50;

  /**
   * How many suggestions the list shows at once; more can be scrolled.
   */
  public static final int VISIBLE_SUGGESTIONS = 10;

  // The command list that opens by itself can hold every command of the server.
  private static final int MAX_COMMAND_SUGGESTIONS = 1000;

  // Not allowed in chat messages: the DEL control character and the section sign (0xA7), which the
  // game would reject as an illegal character.
  private static final char DELETE = 0x7F;
  private static final char SECTION_SIGN = 0xA7;

  private final StringBuilder text = new StringBuilder();
  private int cursor;
  private int selectionAnchor = -1;

  /**
   * First character shown in the input line; moved so the cursor stays visible.
   */
  private int scroll;

  // History of own inputs, oldest first. -1 = editing the draft (not browsing the history).
  private final List<String> history = new ArrayList<>();
  private int historyIndex = -1;
  private String draft = "";

  // Tab completion.
  private final List<String> suggestions = new ArrayList<>();
  private int suggestionIndex = -1;
  private int completionStart;
  private int completionEnd;
  // First suggestion shown in the list.
  private int suggestionScroll;
  // Whether the list is the command list that opened by itself after "/".
  private boolean commandList;
  // Changes whenever the list is replaced, so the widget can cache its width.
  private int suggestionsVersion;
  // Command names (without slash) for the command list; null = no command list.
  private Supplier<Collection<String>> commandSource;
  // Told after every edit by the player, to ask for command suggestions.
  private Runnable editListener;
  // Set while the history replaces the text, which must not open a list.
  private boolean browsingHistory;

  private long lastEditMillis = System.currentTimeMillis();

  public ChatInput(String initialText, Collection<String> history) {
    this.history.addAll(history);
    this.insert(initialText == null ? "" : initialText);
  }

  public String text() {
    return this.text.toString();
  }

  public boolean isEmpty() {
    return this.text.length() == 0;
  }

  public int cursor() {
    return this.cursor;
  }

  public int scroll() {
    return this.scroll;
  }

  public void setScroll(int scroll) {
    this.scroll = Math.max(0, Math.min(scroll, this.text.length()));
  }

  public long lastEditMillis() {
    return this.lastEditMillis;
  }

  public boolean hasSelection() {
    return this.selectionAnchor >= 0 && this.selectionAnchor != this.cursor;
  }

  public int selectionStart() {
    return this.hasSelection() ? Math.min(this.selectionAnchor, this.cursor) : this.cursor;
  }

  public int selectionEnd() {
    return this.hasSelection() ? Math.max(this.selectionAnchor, this.cursor) : this.cursor;
  }

  public String selectedText() {
    return this.text.substring(this.selectionStart(), this.selectionEnd());
  }

  // ---------------------------------------------------------------------------------------------
  // Editing
  // ---------------------------------------------------------------------------------------------

  /**
   * Replaces the selection (or inserts at the cursor) with the text. Control characters and the
   * section sign are dropped, line breaks become spaces, and the result is cut at
   * {@link #MAX_LENGTH}.
   */
  public void insert(String value) {
    StringBuilder clean = new StringBuilder(value.length());
    for (int i = 0; i < value.length(); i++) {
      char character = value.charAt(i);
      if (character == '\n' || character == '\r' || character == '\t') {
        clean.append(' ');
      } else if (character >= ' ' && character != DELETE && character != SECTION_SIGN) {
        clean.append(character);
      }
    }

    this.deleteSelection();
    int room = MAX_LENGTH - this.text.length();
    if (room <= 0) {
      return;
    }
    String insertion = clean.length() > room ? clean.substring(0, room) : clean.toString();
    this.text.insert(this.cursor, insertion);
    this.cursor += insertion.length();
    this.edited();
  }

  /**
   * Replaces the whole text, for example with a suggested command.
   */
  public void setText(String value) {
    this.text.setLength(0);
    this.cursor = 0;
    this.selectionAnchor = -1;
    this.scroll = 0;
    this.insert(value);
  }

  public void deleteBackward(boolean word) {
    if (this.deleteSelection()) {
      this.edited();
      return;
    }
    if (this.cursor == 0) {
      return;
    }
    int start = word ? this.wordStartBefore(this.cursor) : this.cursor - 1;
    this.text.delete(start, this.cursor);
    this.cursor = start;
    this.edited();
  }

  public void deleteForward(boolean word) {
    if (this.deleteSelection()) {
      this.edited();
      return;
    }
    if (this.cursor >= this.text.length()) {
      return;
    }
    int end = word ? this.wordEndAfter(this.cursor) : this.cursor + 1;
    this.text.delete(this.cursor, end);
    this.edited();
  }

  private boolean deleteSelection() {
    if (!this.hasSelection()) {
      this.selectionAnchor = -1;
      return false;
    }
    int start = this.selectionStart();
    this.text.delete(start, this.selectionEnd());
    this.cursor = start;
    this.selectionAnchor = -1;
    return true;
  }

  /**
   * Removes the selected text and returns it (Ctrl+X).
   */
  public String cutSelection() {
    if (!this.hasSelection()) {
      return "";
    }
    String selected = this.selectedText();
    this.deleteSelection();
    this.edited();
    return selected;
  }

  private void edited() {
    this.historyIndex = -1;
    this.clearSuggestions();
    this.lastEditMillis = System.currentTimeMillis();
    if (!this.browsingHistory) {
      this.updateCommandList();
      if (this.editListener != null) {
        this.editListener.run();
      }
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Cursor and selection
  // ---------------------------------------------------------------------------------------------

  public void moveCursor(int delta, boolean word, boolean select) {
    int target;
    if (word) {
      target = delta < 0 ? this.wordStartBefore(this.cursor) : this.wordEndAfter(this.cursor);
    } else if (!select && this.hasSelection()) {
      // Like most text fields: an arrow key without shift collapses the selection to its side.
      target = delta < 0 ? this.selectionStart() : this.selectionEnd();
    } else {
      target = this.cursor + delta;
    }
    this.setCursor(target, select);
  }

  public void setCursor(int position, boolean select) {
    position = Math.max(0, Math.min(position, this.text.length()));
    if (select) {
      if (this.selectionAnchor < 0) {
        this.selectionAnchor = this.cursor;
      }
    } else {
      this.selectionAnchor = -1;
    }
    this.cursor = position;
    this.lastEditMillis = System.currentTimeMillis();
    this.clearSuggestions();
  }

  public void selectAll() {
    this.selectionAnchor = 0;
    this.cursor = this.text.length();
  }

  private int wordStartBefore(int position) {
    int index = position;
    while (index > 0 && this.text.charAt(index - 1) == ' ') {
      index--;
    }
    while (index > 0 && this.text.charAt(index - 1) != ' ') {
      index--;
    }
    return index;
  }

  private int wordEndAfter(int position) {
    int index = position;
    int length = this.text.length();
    while (index < length && this.text.charAt(index) == ' ') {
      index++;
    }
    while (index < length && this.text.charAt(index) != ' ') {
      index++;
    }
    return index;
  }

  // ---------------------------------------------------------------------------------------------
  // History of own inputs
  // ---------------------------------------------------------------------------------------------

  /**
   * Shows an older (-1) or newer (+1) own input. Going past the newest one returns to the text
   * that was being typed.
   */
  public void browseHistory(int direction) {
    if (this.history.isEmpty()) {
      return;
    }

    int index = this.historyIndex;
    if (index < 0) {
      if (direction > 0) {
        return;
      }
      this.draft = this.text();
      index = this.history.size() - 1;
    } else {
      index += direction;
      if (index < 0) {
        return;
      }
    }

    String value;
    if (index >= this.history.size()) {
      index = -1;
      value = this.draft;
    } else {
      value = this.history.get(index);
    }

    // A command from the history does not open the command list, so the arrow keys keep browsing.
    this.browsingHistory = true;
    try {
      this.setText(value);
    } finally {
      this.browsingHistory = false;
    }
    this.clearSuggestions();
    this.historyIndex = index;
  }

  // ---------------------------------------------------------------------------------------------
  // Tab completion
  // ---------------------------------------------------------------------------------------------

  /**
   * Completes the word before the cursor, or moves to the next/previous suggestion if a completion
   * is already running. A word at the start of a text beginning with "/" is completed from the
   * command names, every other word from the player names.
   *
   * @param commandNames commands the server allows, without slash
   * @param playerNames  names of the players in the tab list
   * @param backwards    shift held: go to the previous suggestion
   */
  public void complete(
      Collection<String> commandNames,
      Collection<String> playerNames,
      boolean backwards
  ) {
    if (!this.suggestions.isEmpty()) {
      this.moveSuggestion(backwards ? -1 : 1);
      return;
    }

    this.selectionAnchor = -1;
    int start = this.wordStartBefore(this.cursor);
    // wordStartBefore skips trailing spaces; completion only works on the word touching the cursor.
    if (start < this.cursor && this.text.charAt(this.cursor - 1) == ' ') {
      start = this.cursor;
    }
    String word = this.text.substring(start, this.cursor);

    boolean command = start == 0 && word.startsWith("/");
    String prefix = (command ? word.substring(1) : word).toLowerCase(Locale.ROOT);
    TreeSet<String> matches = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    for (String candidate : command ? commandNames : playerNames) {
      if (candidate != null && !candidate.isEmpty()
          && candidate.toLowerCase(Locale.ROOT).startsWith(prefix)) {
        matches.add(command ? "/" + candidate : candidate);
        if (matches.size() >= MAX_SUGGESTIONS) {
          break;
        }
      }
    }
    if (matches.isEmpty() || (matches.size() == 1 && matches.first().equals(word))) {
      return;
    }

    this.suggestions.addAll(matches);
    this.suggestionsVersion++;
    this.suggestionIndex = backwards ? this.suggestions.size() - 1 : 0;
    this.completionStart = start;
    this.completionEnd = this.cursor;
    this.suggestionScroll = 0;
    this.keepSelectionVisible();
    this.applySuggestion();
  }

  /**
   * Sets where the command list takes the command names from. From then on, a text that starts
   * with "/" and has no space yet opens the list of matching commands by itself, like the
   * Minecraft chat.
   *
   * @param commandSource the command names the server allows, without slash
   */
  public void setCommandSource(Supplier<Collection<String>> commandSource) {
    this.commandSource = commandSource;
    this.updateCommandList();
  }

  /**
   * Opens, narrows or closes the command list for the current text. Nothing is selected and the
   * text stays as typed until the player picks a command.
   */
  private void updateCommandList() {
    if (this.commandSource == null) {
      return;
    }
    String typed = this.text();
    if (!typed.startsWith("/") || typed.indexOf(' ') >= 0) {
      if (this.commandList) {
        this.clearSuggestions();
      }
      return;
    }

    String prefix = typed.substring(1).toLowerCase(Locale.ROOT);
    TreeSet<String> matches = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    Collection<String> names = this.commandSource.get();
    if (names != null) {
      for (String name : names) {
        if (name != null && !name.isEmpty() && name.indexOf(' ') < 0
            && name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
          matches.add("/" + name);
          if (matches.size() >= MAX_COMMAND_SUGGESTIONS) {
            break;
          }
        }
      }
    }

    this.clearSuggestions();
    if (matches.isEmpty() || (matches.size() == 1 && matches.first().equalsIgnoreCase(typed))) {
      return;
    }
    this.suggestions.addAll(matches);
    this.suggestionsVersion++;
    this.commandList = true;
    this.completionStart = 0;
    this.completionEnd = typed.length();
  }

  /**
   * Called after every edit by the player (not when the input history replaces the text).
   *
   * @param editListener the listener, or {@code null} for none
   */
  public void setEditListener(Runnable editListener) {
    this.editListener = editListener;
  }

  /**
   * Shows the suggestions Minecraft's command system gave for the current text, like the list of
   * the Minecraft chat: nothing is picked and the text stays as typed until the player picks one.
   *
   * @param start first character of the text the suggestions replace
   * @param end   character after the replaced part
   * @param texts the suggestions
   */
  public void showCommandSuggestions(int start, int end, List<String> texts) {
    this.clearSuggestions();
    if (texts.isEmpty() || start < 0 || start > end || end > this.text.length()) {
      return;
    }
    String typed = this.text.substring(start, end);
    if (texts.size() == 1 && texts.get(0).equalsIgnoreCase(typed)) {
      return;
    }
    for (String suggestion : texts) {
      if (suggestion != null && !suggestion.isEmpty()) {
        this.suggestions.add(suggestion);
        if (this.suggestions.size() >= MAX_COMMAND_SUGGESTIONS) {
          break;
        }
      }
    }
    if (this.suggestions.isEmpty()) {
      return;
    }
    this.suggestionsVersion++;
    this.commandList = true;
    this.completionStart = start;
    this.completionEnd = end;
  }

  /**
   * Whether the list is the command list that opened by itself after "/" and the player has
   * picked an entry with the arrow keys or Tab; Enter then takes that command instead of sending.
   */
  public boolean hasPickedCommand() {
    return this.commandList && this.suggestionIndex >= 0;
  }

  /**
   * Takes the picked suggestion (already in the text) and closes the list.
   */
  public void acceptPicked() {
    if (this.suggestionIndex >= 0) {
      this.clearSuggestions();
    }
  }

  private void applySuggestion() {
    String suggestion = this.suggestions.get(this.suggestionIndex);
    int room = MAX_LENGTH - (this.text.length() - (this.completionEnd - this.completionStart));
    if (suggestion.length() > room) {
      return;
    }
    this.text.replace(this.completionStart, this.completionEnd, suggestion);
    this.completionEnd = this.completionStart + suggestion.length();
    this.cursor = this.completionEnd;
    this.lastEditMillis = System.currentTimeMillis();
  }

  /**
   * Moves to the previous (-1) or next (+1) suggestion while the list is open (arrow keys).
   *
   * @return false if no list is open
   */
  public boolean moveSuggestion(int direction) {
    if (this.suggestions.isEmpty()) {
      return false;
    }
    int size = this.suggestions.size();
    if (this.suggestionIndex < 0) {
      // Nothing picked yet (command list): both arrows start at the first entry.
      this.suggestionIndex = 0;
    } else {
      this.suggestionIndex = Math.floorMod(this.suggestionIndex + direction, size);
    }
    this.keepSelectionVisible();
    this.applySuggestion();
    return true;
  }

  /**
   * Scrolls the list without changing the pick (mouse wheel).
   *
   * @param delta positive scrolls down (towards later entries)
   */
  public void scrollSuggestions(int delta) {
    int max = Math.max(0, this.suggestions.size() - VISIBLE_SUGGESTIONS);
    this.suggestionScroll = Math.max(0, Math.min(max, this.suggestionScroll + delta));
  }

  /**
   * The first suggestion the list shows.
   */
  public int suggestionScroll() {
    return this.suggestionScroll;
  }

  /**
   * Changes whenever the list gets other entries.
   */
  public int suggestionsVersion() {
    return this.suggestionsVersion;
  }

  private void keepSelectionVisible() {
    if (this.suggestionIndex < 0) {
      return;
    }
    if (this.suggestionIndex < this.suggestionScroll) {
      this.suggestionScroll = this.suggestionIndex;
    } else if (this.suggestionIndex >= this.suggestionScroll + VISIBLE_SUGGESTIONS) {
      this.suggestionScroll = this.suggestionIndex - VISIBLE_SUGGESTIONS + 1;
    }
  }

  /**
   * Takes the clicked suggestion and closes the list.
   */
  public void acceptSuggestion(int index) {
    if (index < 0 || index >= this.suggestions.size()) {
      return;
    }
    this.suggestionIndex = index;
    this.applySuggestion();
    this.clearSuggestions();
  }

  public List<String> suggestions() {
    return this.suggestions;
  }

  public int suggestionIndex() {
    return this.suggestionIndex;
  }

  public void clearSuggestions() {
    if (!this.suggestions.isEmpty()) {
      this.suggestionsVersion++;
    }
    this.suggestions.clear();
    this.suggestionIndex = -1;
    this.suggestionScroll = 0;
    this.commandList = false;
  }

  /**
   * The text as it is sent: trimmed and with runs of spaces collapsed, like the Minecraft chat.
   */
  public String normalizedText() {
    return this.text().trim().replaceAll(" {2,}", " ");
  }
}
