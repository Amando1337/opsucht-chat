package de.amando.opsuchtchat.v1_21_11;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.SuggestionContext;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import de.amando.opsuchtchat.core.command.CommandSuggestionBridge;
import de.amando.opsuchtchat.core.command.CommandSuggestionList;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.labymod.api.models.Implements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;

/**
 * Command suggestions through Minecraft's own command tree, the same way the Minecraft chat
 * ({@code CommandSuggestions}) gets them: parse the input with the command dispatcher the server
 * sent, then ask it for completions. Nodes whose suggestions only the server knows make Minecraft
 * send its normal suggestion request; the answer completes the future. Uses only public Minecraft
 * methods: no mixin, no access widener, no reflection.
 */
@Singleton
@Implements(CommandSuggestionBridge.class)
public class VersionedCommandSuggestionBridge implements CommandSuggestionBridge {

  private static final int MAX_DESCRIBED_CHILDREN = 20;

  @Inject
  public VersionedCommandSuggestionBridge() {
  }

  @Override
  public CompletableFuture<CommandSuggestionList> suggest(String text, int cursor) {
    ClientPacketListener connection = Minecraft.getInstance().getConnection();
    if (connection == null) {
      return null;
    }
    if (cursor < 1 || cursor > text.length()) {
      // Like the Minecraft chat: no suggestions with the cursor before the command ("Can't find
      // node before cursor").
      return null;
    }
    CommandDispatcher<ClientSuggestionProvider> dispatcher = connection.getCommands();
    return dispatcher.getCompletionSuggestions(parse(connection, text), cursor)
        .thenApply(VersionedCommandSuggestionBridge::convert);
  }

  @Override
  public String describe(String text, int cursor) {
    ClientPacketListener connection = Minecraft.getInstance().getConnection();
    if (connection == null) {
      return "not connected";
    }
    ParseResults<ClientSuggestionProvider> parse = parse(connection, text);
    SuggestionContext<ClientSuggestionProvider> context =
        parse.getContext().findSuggestionContext(cursor);
    StringBuilder description = new StringBuilder("node '")
        .append(context.parent.getName())
        .append("' from ")
        .append(context.startPos)
        .append(", ")
        .append(context.parent.getChildren().size())
        .append(" possible next parts:");
    int described = 0;
    for (CommandNode<ClientSuggestionProvider> child : context.parent.getChildren()) {
      if (described++ >= MAX_DESCRIBED_CHILDREN) {
        description.append(" ...");
        break;
      }
      description.append(' ').append(child.getUsageText());
      if (child instanceof ArgumentCommandNode<?, ?> argument) {
        description.append(argument.getCustomSuggestions() == null
            ? "(" + argument.getType() + ", no server suggestions)"
            : "(" + argument.getType() + ", suggestions)");
      }
    }
    return description.toString();
  }

  private static ParseResults<ClientSuggestionProvider> parse(
      ClientPacketListener connection,
      String text
  ) {
    StringReader reader = new StringReader(text);
    if (reader.canRead() && reader.peek() == '/') {
      reader.skip();
    }
    return connection.getCommands().parse(reader, connection.getSuggestionsProvider());
  }

  private static CommandSuggestionList convert(Suggestions suggestions) {
    List<String> texts = new ArrayList<>(suggestions.getList().size());
    for (Suggestion suggestion : suggestions.getList()) {
      texts.add(suggestion.getText());
    }
    return new CommandSuggestionList(
        suggestions.getRange().getStart(),
        suggestions.getRange().getEnd(),
        texts
    );
  }
}
