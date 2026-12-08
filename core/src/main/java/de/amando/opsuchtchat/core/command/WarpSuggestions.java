package de.amando.opsuchtchat.core.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Warp names from the addon settings, suggested after "/warp " in addition to what the server
 * suggests. The server's suggestions are still asked for on every key press, so a new warp shows
 * up as soon as the server knows it; this list only fills in if the server suggests nothing.
 *
 * <p>Pure Java without LabyMod dependencies, so the filter check in the test sources can use
 * it.</p>
 */
public final class WarpSuggestions {

  private static final Pattern WARP_ARGUMENT = Pattern.compile("^/warp (\\S*)$",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern SEPARATORS = Pattern.compile("[,;\\s]+");

  private WarpSuggestions() {
  }

  /**
   * The configured warp names that fit the text, if the cursor is in the warp name of "/warp".
   *
   * @param text       the input
   * @param cursor     position of the text cursor
   * @param configured the warp names from the settings, separated by commas or spaces
   * @return the matching names, or {@code null} if the text is not "/warp " plus a name
   */
  public static CommandSuggestionList suggest(String text, int cursor, String configured) {
    return suggest(WARP_ARGUMENT, text, cursor, configured);
  }

  /**
   * The configured names that fit the text, if the cursor is in the first argument of a command.
   *
   * @param argument   matches the whole text, group 1 is the typed argument
   * @param text       the input
   * @param cursor     position of the text cursor
   * @param configured the names from the settings, separated by commas or spaces
   * @return the matching names, or {@code null} if the pattern does not match
   */
  static CommandSuggestionList suggest(Pattern argument, String text, int cursor,
      String configured) {
    if (text == null || configured == null || cursor != text.length()) {
      return null;
    }
    Matcher matcher = argument.matcher(text);
    if (!matcher.matches()) {
      return null;
    }
    String typed = matcher.group(1).toLowerCase(Locale.ROOT);
    List<String> names = new ArrayList<>();
    for (String name : SEPARATORS.split(configured.trim())) {
      if (!name.isEmpty() && name.toLowerCase(Locale.ROOT).startsWith(typed)
          && !containsIgnoreCase(names, name)) {
        names.add(name);
      }
    }
    if (names.isEmpty()) {
      return null;
    }
    return new CommandSuggestionList(matcher.start(1), text.length(), names);
  }

  /**
   * Joins the server's suggestions and the configured warp names, sorted and without names that
   * differ only in case. The server's spelling wins.
   *
   * @param server     the server's suggestions, or {@code null}
   * @param configured the configured names, or {@code null}
   * @return the joined suggestions, or {@code null} if both are {@code null}
   */
  public static CommandSuggestionList merge(
      CommandSuggestionList server,
      CommandSuggestionList configured
  ) {
    if (configured == null) {
      return server;
    }
    if (server == null || server.texts().isEmpty()) {
      return configured;
    }
    if (server.start() != configured.start() || server.end() != configured.end()) {
      // The server's suggestions are for another part of the text: they win.
      return server;
    }
    TreeMap<String, String> joined = new TreeMap<>();
    for (String text : server.texts()) {
      joined.putIfAbsent(text.toLowerCase(Locale.ROOT), text);
    }
    for (String text : configured.texts()) {
      joined.putIfAbsent(text.toLowerCase(Locale.ROOT), text);
    }
    return new CommandSuggestionList(server.start(), server.end(),
        new ArrayList<>(joined.values()));
  }

  private static boolean containsIgnoreCase(List<String> names, String name) {
    for (String existing : names) {
      if (existing.equalsIgnoreCase(name)) {
        return true;
      }
    }
    return false;
  }
}
