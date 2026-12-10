package de.amando.opsuchtchat.core.chat;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.event.ClickEvent;
import net.labymod.api.client.component.event.HoverEvent;
import net.labymod.api.client.component.format.NamedTextColor;
import net.labymod.api.client.component.format.TextColor;
import net.labymod.api.client.component.format.TextDecoration;
import net.labymod.api.util.I18n;

/**
 * The OPSUCHT line under a teleport request, "OPSUCHT » Klicke, um die Anfrage von Name
 * anzunehmen", where the whole line accepts. In the tab chat it becomes "OPSUCHT » Anfrage von
 * Name: [Annehmen] [Ablehnen]": only the green button accepts (the server's own click command),
 * the red one denies.
 */
public final class TeleportButtons {

  private static final Pattern CLICK_LINE = Pattern.compile(
      "Klicke,? um die (?:Teleport-?)?Anfrage von (\\S+) anzunehmen");

  private TeleportButtons() {
  }

  /** The requesting player of a "Klicke, um die Anfrage von Name anzunehmen" line, or null. */
  public static String requester(String plainText) {
    if (plainText == null) {
      return null;
    }
    Matcher matcher = CLICK_LINE.matcher(plainText);
    return matcher.find() ? matcher.group(1).replaceAll("[.!]+$", "") : null;
  }

  /**
   * The command that denies the request whose accept command is given: "/tpaccept Name" becomes
   * "/tpdeny Name". Without a known accept word "/tpdeny Name".
   */
  public static String denyCommand(String acceptCommand, String name) {
    if (acceptCommand != null) {
      String lower = acceptCommand.toLowerCase(Locale.ROOT);
      int index = lower.indexOf("accept");
      if (index >= 0) {
        return acceptCommand.substring(0, index) + "deny"
            + acceptCommand.substring(index + "accept".length());
      }
      index = lower.indexOf("annehmen");
      if (index >= 0) {
        return acceptCommand.substring(0, index) + "ablehnen"
            + acceptCommand.substring(index + "annehmen".length());
      }
    }
    return "/tpdeny " + name;
  }

  /** The first command a click on the message runs, or null. */
  public static String acceptCommand(Component component) {
    if (component == null) {
      return null;
    }
    ClickEvent click = component.style().getClickEvent();
    if (click != null && click.action() == ClickEvent.Action.RUN_COMMAND
        && click.getValue() != null && !click.getValue().isBlank()) {
      return click.getValue().trim();
    }
    for (Component child : component.getChildren()) {
      String command = acceptCommand(child);
      if (command != null) {
        return command;
      }
    }
    return null;
  }

  /**
   * The line with buttons for a "Klicke, um die Anfrage von Name anzunehmen" message, or null if
   * it is not one (or it has no command to run).
   */
  public static Component rebuild(Component component, String plainText) {
    String name = requester(plainText);
    String accept = name == null ? null : acceptCommand(component);
    if (accept == null) {
      return null;
    }
    String deny = denyCommand(accept, name);
    return Component.empty()
        .append(Component.text("OPSUCHT", NamedTextColor.RED).decorate(TextDecoration.BOLD))
        .append(Component.text(" » ", NamedTextColor.DARK_GRAY))
        .append(Component.text(I18n.translate("opsuchtchat.teleport.requestFrom") + " ",
            NamedTextColor.GRAY))
        .append(Component.text(name, NamedTextColor.AQUA))
        .append(Component.text(": ", NamedTextColor.GRAY))
        .append(button(I18n.translate("opsuchtchat.teleport.accept"), NamedTextColor.GREEN,
            accept, I18n.translate("opsuchtchat.teleport.acceptHover", name)))
        .append(Component.text(" "))
        .append(button(I18n.translate("opsuchtchat.teleport.deny"), NamedTextColor.RED,
            deny, I18n.translate("opsuchtchat.teleport.denyHover", name)));
  }

  private static Component button(String label, TextColor color, String command,
      String hover) {
    return Component.text("[" + label + "]", color)
        .decorate(TextDecoration.BOLD)
        .clickEvent(ClickEvent.runCommand(command))
        .hoverEvent(HoverEvent.showText(Component.text(hover + "\n" + command,
            NamedTextColor.GRAY)));
  }
}
