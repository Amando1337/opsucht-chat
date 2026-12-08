package de.amando.opsuchtchat.core.chat;

import java.util.ArrayList;
import java.util.List;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.TextComponent;
import net.labymod.api.client.component.event.ClickEvent;
import net.labymod.api.client.component.serializer.plain.PlainTextComponentSerializer;

/**
 * Component helpers for received messages.
 */
public final class ChatComponents {

  private ChatComponents() {
  }

  /**
   * The values of all click events in the message (commands of buttons like [Annehmen]), one per
   * line, for recognizing messages by what their buttons do.
   *
   * @param component the message
   * @return the click values, empty if there are none
   */
  public static String clickCommands(Component component) {
    StringBuilder builder = new StringBuilder();
    collectClickCommands(component, builder);
    return builder.toString();
  }

  private static void collectClickCommands(Component node, StringBuilder builder) {
    if (node == null) {
      return;
    }
    ClickEvent clickEvent = node.style().getClickEvent();
    if (clickEvent != null && clickEvent.getValue() != null) {
      builder.append(clickEvent.getValue().trim()).append('\n');
    }
    for (Component child : node.getChildren()) {
      collectClickCommands(child, builder);
    }
  }

  /**
   * Returns a copy of the component without its first {@code count} characters, for removing a
   * time prefix that another mod put in front of the message. Styles, click and hover events of the
   * remaining text are kept.
   *
   * <p>Only plain text parts are cut. If the prefix is not made of plain text (for example a
   * translated part), the component is returned unchanged.</p>
   *
   * @param component the message
   * @param count     how many characters to remove from the start
   * @return the shortened copy, or {@code component} itself if nothing could be removed
   */
  public static Component removeLeadingCharacters(Component component, int count) {
    if (count <= 0) {
      return component;
    }
    int[] remaining = {count};
    Component result = cut(component, remaining);
    return result == null || remaining[0] > 0 ? component : result;
  }

  /**
   * Returns a copy of the component with only its first {@code count} characters, for removing
   * lines at the end of a message. Styles, click and hover events of the kept text are kept.
   *
   * <p>If a part that is not plain text lies in the kept text, the component is returned
   * unchanged, because its length is not known.</p>
   *
   * @param component the message
   * @param count     how many characters to keep
   * @return the shortened copy, or {@code component} itself if it could not be shortened
   */
  public static Component keepLeadingCharacters(Component component, int count) {
    if (count < 0) {
      return component;
    }
    int[] remaining = {count};
    Component result = keep(component, remaining);
    return result == null ? component : result;
  }

  /**
   * @return the shortened copy, or {@code null} if a part that is not plain text would be kept
   */
  private static Component keep(Component node, int[] remaining) {
    Component copy;
    if (node instanceof TextComponent textComponent) {
      String text = textComponent.getText();
      int take = Math.min(text.length(), remaining[0]);
      remaining[0] -= take;
      copy = Component.text(text.substring(0, take)).style(node.style());
    } else {
      // Another kind of part (translated text, icon, ...): kept whole if it fits completely.
      Component alone = node.copy().setChildren(new ArrayList<>());
      int length = ownLength(alone);
      if (length > remaining[0]) {
        return null;
      }
      remaining[0] -= length;
      copy = alone;
    }

    List<Component> children = node.getChildren();
    if (!children.isEmpty()) {
      List<Component> newChildren = new ArrayList<>(children.size());
      for (Component child : children) {
        if (remaining[0] <= 0) {
          break;
        }
        Component keptChild = keep(child, remaining);
        if (keptChild == null) {
          return null;
        }
        newChildren.add(keptChild);
      }
      copy = copy.setChildren(newChildren);
    }
    return copy;
  }

  private static int ownLength(Component alone) {
    return PlainTextComponentSerializer.plainText().serialize(alone).length();
  }

  /**
   * @return the cut copy, or {@code null} if a part that is not plain text would have to be cut
   */
  private static Component cut(Component node, int[] remaining) {
    Component copy;
    if (remaining[0] <= 0) {
      return node.copy();
    }

    if (node instanceof TextComponent textComponent) {
      String text = textComponent.getText();
      int remove = Math.min(text.length(), remaining[0]);
      remaining[0] -= remove;
      copy = Component.text(text.substring(remove)).style(node.style());
    } else {
      // Another kind of part (translated text, icon, ...): removed whole if it lies completely in
      // the removed text.
      int length = ownLength(node.copy().setChildren(new ArrayList<>()));
      if (length > remaining[0]) {
        return null;
      }
      remaining[0] -= length;
      copy = Component.text("").style(node.style());
    }

    List<Component> children = node.getChildren();
    if (!children.isEmpty()) {
      List<Component> newChildren = new ArrayList<>(children.size());
      for (Component child : children) {
        Component cutChild = cut(child, remaining);
        if (cutChild == null) {
          return null;
        }
        newChildren.add(cutChild);
      }
      copy = copy.setChildren(newChildren);
    }
    return copy;
  }
}
