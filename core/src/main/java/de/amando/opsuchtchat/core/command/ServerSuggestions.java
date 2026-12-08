package de.amando.opsuchtchat.core.command;

import java.util.regex.Pattern;

/**
 * Server names from the addon settings ("Cb1" to "Cb6"), suggested after "/navigator " (the
 * OPSUCHT command to switch servers, e.g. "/navigator Cb3") in addition to what the server
 * suggests. Nothing is sent: the player still presses Enter.
 *
 * <p>Pure Java without LabyMod dependencies, so the filter check in the test sources can use
 * it.</p>
 */
public final class ServerSuggestions {

  private static final Pattern NAVIGATOR_ARGUMENT = Pattern.compile("^/navigator (\\S*)$",
      Pattern.CASE_INSENSITIVE);

  private ServerSuggestions() {
  }

  /**
   * The configured server names that fit the text, if the cursor is in the argument of
   * "/navigator".
   *
   * @param text       the input
   * @param cursor     position of the text cursor
   * @param configured the server names from the settings, separated by commas or spaces
   * @return the matching names, or {@code null}
   */
  public static CommandSuggestionList suggest(String text, int cursor, String configured) {
    return WarpSuggestions.suggest(NAVIGATOR_ARGUMENT, text, cursor, configured);
  }
}
