package de.amando.opsuchtchat.core.booster;

/**
 * The boosters of the OPSUCHT booster menu (/booster), with their names as the server shows them.
 * The id is used for the translation keys and the stored state.
 */
public enum BoosterType {
  FLY("fly", "Fly"),
  FASTER_MINING("fasterMining", "Schneller abbauen"),
  JOB_XP("jobXp", "Job XP"),
  JOB_MONEY("jobMoney", "Job Geld"),
  STRENGTH("strength", "Stärke"),
  MORE_HEARTS("moreHearts", "Mehr Herzen"),
  JOB_MONEY_SPECIFIC("jobMoneySpecific", "Job Geld (Spezifisch)"),
  JOB_XP_SPECIFIC("jobXpSpecific", "Job XP (Spezifisch)"),
  JOB_TREASURE("jobTreasure", "Job Schatz Chance"),
  KEEP_INVENTORY("keepInventory", "Inventar behalten");

  private static final BoosterType[] VALUES = values();

  private final String id;
  private final String serverName;

  BoosterType(String id, String serverName) {
    this.id = id;
    this.serverName = serverName;
  }

  public String id() {
    return this.id;
  }

  public String serverName() {
    return this.serverName;
  }

  /** The booster with this name in the menu, or {@code null}. */
  public static BoosterType byServerName(String name) {
    if (name == null) {
      return null;
    }
    String trimmed = name.trim();
    for (BoosterType type : VALUES) {
      if (type.serverName.equalsIgnoreCase(trimmed)) {
        return type;
      }
    }
    return null;
  }

  /** The booster with this id, or {@code null}. */
  public static BoosterType byId(String id) {
    for (BoosterType type : VALUES) {
      if (type.id.equals(id)) {
        return type;
      }
    }
    return null;
  }
}
