package de.amando.opsuchtchat.core.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.TextComponent;
import net.labymod.api.client.component.format.NamedTextColor;

/**
 * Shows known real names behind nicks: "~daBinne" becomes "~daBinne (Bine123)" with the real name
 * in gray. Styles, click and hover events of the message stay as they are.
 */
public final class RealNameDecorator {

  private static final Pattern WORD = Pattern.compile("[A-Za-z0-9_]{1,16}");

  private RealNameDecorator() {
  }

  /**
   * @param component the message
   * @param realName  the real name of a nick (without "~"), or {@code null} if unknown
   * @return a copy with the real names added, or {@code component} itself if there are none
   */
  public static Component decorate(Component component, Function<String, String> realName) {
    StringBuilder before = new StringBuilder();
    boolean[] changed = {false};
    Component result = decorate(component, realName, before, changed);
    return changed[0] ? result : component;
  }

  private static Component decorate(Component node, Function<String, String> realName,
      StringBuilder before, boolean[] changed) {
    Component copy;
    if (node instanceof TextComponent textComponent) {
      String text = textComponent.getText();
      copy = withRealNames(text, node, realName, before, changed);
      before.append(text);
    } else {
      copy = node.copy().setChildren(new ArrayList<>());
    }
    List<Component> children = node.getChildren();
    if (!children.isEmpty()) {
      List<Component> newChildren = new ArrayList<>(children.size() + 1);
      if (copy.getChildren() != null) {
        newChildren.addAll(copy.getChildren());
      }
      for (Component child : children) {
        newChildren.add(decorate(child, realName, before, changed));
      }
      copy = copy.setChildren(newChildren);
    }
    return copy;
  }

  /**
   * The text part with real names inserted after each known nick, as a text component with the
   * style of {@code node} (the inserted names as gray children).
   */
  private static Component withRealNames(String text, Component node,
      Function<String, String> realName, StringBuilder before, boolean[] changed) {
    List<Component> parts = new ArrayList<>();
    int from = 0;
    Matcher matcher = WORD.matcher(text);
    while (matcher.find()) {
      int start = matcher.start();
      int end = matcher.end();
      char previous = start > 0 ? text.charAt(start - 1)
          : before.length() > 0 ? before.charAt(before.length() - 1) : ' ';
      if (previous != '~' || end < text.length() && isNameChar(text.charAt(end))) {
        continue;
      }
      String real = realName.apply(matcher.group());
      if (real == null || real.equalsIgnoreCase(matcher.group())
          || text.startsWith(" (" + real + ")", end)) {
        continue;
      }
      parts.add(Component.text(text.substring(from, end)).style(node.style()));
      parts.add(Component.text(" (" + real + ")", NamedTextColor.GRAY));
      from = end;
    }
    if (parts.isEmpty()) {
      return Component.text(text).style(node.style());
    }
    changed[0] = true;
    Component rest = Component.text(text.substring(from)).style(node.style());
    // The first part carries the style; the rest follow as its children so the order is kept.
    Component first = parts.get(0);
    List<Component> following = new ArrayList<>(parts.subList(1, parts.size()));
    following.add(rest);
    return first.setChildren(following);
  }

  private static boolean isNameChar(char c) {
    return c == '_' || Character.isLetterOrDigit(c);
  }
}
