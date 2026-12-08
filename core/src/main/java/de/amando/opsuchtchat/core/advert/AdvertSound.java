package de.amando.opsuchtchat.core.advert;

import net.labymod.api.client.resources.ResourceLocation;

/**
 * Sounds the advert reminder can play. Only built-in Minecraft sounds that exist in every
 * supported version (1.21.11 to 26.x), so no sound files are shipped with the addon.
 */
public enum AdvertSound {

  PLING("block.note_block.pling"),
  BELL("block.note_block.bell"),
  CHIME("block.note_block.chime"),
  AMETHYST("block.amethyst_block.chime"),
  EXPERIENCE("entity.experience_orb.pickup"),
  LEVEL_UP("entity.player.levelup"),
  VILLAGE_BELL("block.bell.use"),
  XYLOPHONE("block.note_block.xylophone");

  private final String id;
  private ResourceLocation location;

  AdvertSound(String id) {
    this.id = id;
  }

  public ResourceLocation location() {
    if (this.location == null) {
      this.location = ResourceLocation.create("minecraft", this.id);
    }
    return this.location;
  }

  /** Translation key of the name shown in the settings and the HUD editor. */
  public String translationKey() {
    return "opsuchtchat.settings.advertReminderSoundType.entries." + this.name().toLowerCase();
  }

  /** The next (or previous) sound, wrapping around at the ends of the list. */
  public AdvertSound step(int direction) {
    AdvertSound[] all = values();
    return all[Math.floorMod(this.ordinal() + direction, all.length)];
  }
}
