package de.amando.opsuchtchat.core.item;

import net.labymod.api.client.component.format.Style;
import net.labymod.api.client.world.item.ItemStack;
import net.labymod.api.reference.annotation.Referenceable;

/**
 * The full item of an item hover ("[Mini-Bohrer]" after "[item]" in the chat), with its
 * enchantments, lore and other data. The LabyMod API only gives the item type of such a hover, so
 * this is implemented in the version-dependent game-runner module for every supported Minecraft
 * version.
 */
@Referenceable
public interface ItemHoverBridge {

  /**
   * The item a text part shows when hovered, or {@code null} if it shows none.
   *
   * @param style the style of the hovered text part
   */
  ItemStack hoverItem(Style style);

  /** Whether Minecraft shows the advanced item tooltips (F3 + H). */
  boolean advancedTooltips();
}
