package de.amando.opsuchtchat.core.command;

import java.util.List;

/**
 * Suggestions for a command, as Minecraft's command system gives them: the texts and the part of
 * the input they replace.
 *
 * <p>Pure Java without LabyMod dependencies, so the filter check in the test sources can use
 * it.</p>
 *
 * @param start first character of the input the suggestions replace
 * @param end   character after the replaced part
 * @param texts the suggestions, in the order Minecraft sorts them
 */
public record CommandSuggestionList(int start, int end, List<String> texts) {

  public CommandSuggestionList {
    texts = List.copyOf(texts);
  }

  /**
   * The same suggestions for the input without a prefix the tab puts in front when sending: asked
   * for "/msg Joh", they are shown for the typed "Joh" of a tab with the send prefix "/msg ".
   *
   * @param prefixLength length of the prefix that is not in the input
   * @return the suggestions with their range moved by the prefix, or {@code null} if they replace
   *     part of the prefix (e.g. the command name itself)
   */
  public CommandSuggestionList withoutPrefix(int prefixLength) {
    if (prefixLength <= 0) {
      return this;
    }
    if (this.start < prefixLength) {
      return null;
    }
    return new CommandSuggestionList(this.start - prefixLength, this.end - prefixLength,
        this.texts);
  }
}
