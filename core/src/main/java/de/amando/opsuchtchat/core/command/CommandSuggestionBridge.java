package de.amando.opsuchtchat.core.command;

import java.util.concurrent.CompletableFuture;
import net.labymod.api.reference.annotation.Referenceable;

/**
 * Command suggestions the way the Minecraft chat shows them while typing a command: command names,
 * sub-commands and arguments, including the ones only the server knows (warp names, players,
 * ...). Asking the server is what the normal Minecraft chat does on every key press; no command is
 * sent.
 *
 * <p>The LabyMod API only gives the command names ({@code ClientPacketListener#getCommandNames}),
 * not the command tree, so this is implemented in the version-dependent game-runner module for
 * every supported Minecraft version. Without an implementation the chat input falls back to the
 * command names.</p>
 */
@Referenceable
public interface CommandSuggestionBridge {

  /**
   * Asks Minecraft's command system for suggestions for the text at the cursor. Only called while
   * the player types.
   *
   * @param text   the input, starting with "/"
   * @param cursor position of the text cursor
   * @return the suggestions once known (server suggestions arrive later), or {@code null} if not
   *     connected to a server
   */
  CompletableFuture<CommandSuggestionList> suggest(String text, int cursor);

  /**
   * Describes for the log which command node the cursor is in and what may follow, to find out why
   * suggestions are missing. Only used when the player turned on logging the suggestions.
   *
   * @param text   the input, starting with "/"
   * @param cursor position of the text cursor
   * @return a short description
   */
  default String describe(String text, int cursor) {
    return "";
  }
}
