package de.amando.opsuchtchat.v1_21_11;

import de.amando.opsuchtchat.core.item.ItemHoverBridge;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.labymod.api.client.component.format.Style;
import net.labymod.api.client.world.item.ItemStack;
import net.labymod.api.models.Implements;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.HoverEvent;

/**
 * Reads the item of a "show item" hover from Minecraft's own text style, the way the Minecraft
 * chat shows it. LabyMod's styles and item stacks are Minecraft's own objects, so this needs no
 * mixin, access widener or reflection.
 */
@Singleton
@Implements(ItemHoverBridge.class)
public class VersionedItemHoverBridge implements ItemHoverBridge {

  @Inject
  public VersionedItemHoverBridge() {
  }

  @Override
  public ItemStack hoverItem(Style style) {
    Object raw = style;
    if (!(raw instanceof net.minecraft.network.chat.Style minecraftStyle)
        || !(minecraftStyle.getHoverEvent() instanceof HoverEvent.ShowItem showItem)) {
      return null;
    }
    Object stack = showItem.item();
    return stack instanceof ItemStack itemStack ? itemStack : null;
  }

  @Override
  public boolean advancedTooltips() {
    return Minecraft.getInstance().options.advancedItemTooltips;
  }
}
