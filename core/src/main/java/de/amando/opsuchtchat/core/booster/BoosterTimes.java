package de.amando.opsuchtchat.core.booster;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The running boosters and when they end, read from the OPSUCHT booster menu (/booster).
 *
 * <p>In the menu every booster has a status pane next to it. Its text is "Nicht aktiv", or
 * "Booster aktiv" with "Aktive Stufe: 4", "Aktiviert von: Name", "Verbleibende Zeit: 3 Tage und
 * 2 Stunden" and "Läuft ab: 14.12. um 00:12 Uhr". The end time is stored, so the remaining time
 * counts down by itself until the menu is opened again.</p>
 *
 * <p>Only reads what the server shows. Pure Java, so the filter check in the test sources can use
 * it.</p>
 */
public final class BoosterTimes {

  /** A running booster. */
  public record Active(BoosterType type, int level, String activatedBy, long expiresAt) {
  }

  static final String ACTIVE = "Booster aktiv";
  static final String INACTIVE = "Nicht aktiv";

  private static final Pattern LEVEL = Pattern.compile("Aktive Stufe:\\s*(\\d+)");
  private static final Pattern BY = Pattern.compile("Aktiviert von:\\s*(\\S+)");
  private static final Pattern EXPIRES = Pattern.compile(
      "L(?:ä|ae)uft ab:\\s*(\\d{1,2})\\.(\\d{1,2})\\.(\\d{2,4})?\\s*(?:um\\s*)?(\\d{1,2}):(\\d{2})");
  private static final Pattern REMAINING = Pattern.compile("Verbleibende Zeit:\\s*(.+)");
  private static final Pattern REMAINING_PART = Pattern.compile(
      "(\\d+)\\s*(Tage?n?|Stunden?|Std|Minuten?|Min|Sekunden?|Sek)", Pattern.CASE_INSENSITIVE);

  private final Map<BoosterType, Active> active = new EnumMap<>(BoosterType.class);

  /** Whether a menu text is the text of a status pane. */
  public static boolean isStatus(String name) {
    if (name == null) {
      return false;
    }
    String trimmed = name.trim();
    return trimmed.equalsIgnoreCase(ACTIVE) || trimmed.equalsIgnoreCase(INACTIVE);
  }

  /**
   * Takes the text of the status pane of a booster.
   *
   * @param type  the booster next to the pane
   * @param lines the plain lines of the pane (name and lore)
   * @param now   the current time
   * @param zone  the time zone of the end time
   * @return whether something changed
   */
  public boolean update(BoosterType type, List<String> lines, long now, ZoneId zone) {
    boolean isActive = false;
    boolean isInactive = false;
    int level = 1;
    String by = "";
    long expiresAt = -1L;
    long remaining = -1L;
    for (String raw : lines) {
      String line = raw == null ? "" : raw.trim();
      if (line.equalsIgnoreCase(ACTIVE)) {
        isActive = true;
      } else if (line.equalsIgnoreCase(INACTIVE)) {
        isInactive = true;
      }
      Matcher matcher = LEVEL.matcher(line);
      if (matcher.find()) {
        level = Integer.parseInt(matcher.group(1));
      }
      matcher = BY.matcher(line);
      if (matcher.find()) {
        by = matcher.group(1);
      }
      long expiry = parseExpiry(line, now, zone);
      if (expiry > 0L) {
        expiresAt = expiry;
      }
      long left = parseRemaining(line);
      if (left > 0L) {
        remaining = left;
      }
    }

    if (isInactive && !isActive) {
      return this.active.remove(type) != null;
    }
    if (!isActive) {
      return false;
    }
    if (expiresAt <= 0L && remaining > 0L) {
      expiresAt = now + remaining;
    }
    if (expiresAt <= now) {
      return this.active.remove(type) != null;
    }
    Active next = new Active(type, level, by, expiresAt);
    Active previous = this.active.put(type, next);
    return !next.equals(previous);
  }

  /** The booster if it is still running at {@code now}, otherwise {@code null}. */
  public Active get(BoosterType type, long now) {
    Active entry = this.active.get(type);
    if (entry == null || entry.expiresAt() <= now) {
      return null;
    }
    return entry;
  }

  /** Whether any booster is still running at {@code now}. */
  public boolean anyActive(long now) {
    for (Active entry : this.active.values()) {
      if (entry.expiresAt() > now) {
        return true;
      }
    }
    return false;
  }

  /**
   * Removes boosters that have run out.
   *
   * @return the boosters that were removed
   */
  public List<BoosterType> removeExpired(long now) {
    List<BoosterType> removed = new ArrayList<>();
    for (BoosterType type : BoosterType.values()) {
      Active entry = this.active.get(type);
      if (entry != null && entry.expiresAt() <= now) {
        this.active.remove(type);
        removed.add(type);
      }
    }
    return removed;
  }

  /** Stored form: "id,level,end,name;..." (names have no "," or ";" on OPSUCHT). */
  public String serialize() {
    StringBuilder builder = new StringBuilder();
    for (Active entry : this.active.values()) {
      if (builder.length() > 0) {
        builder.append(';');
      }
      builder.append(entry.type().id()).append(',').append(entry.level()).append(',')
          .append(entry.expiresAt()).append(',')
          .append(entry.activatedBy().replace(",", "").replace(";", ""));
    }
    return builder.toString();
  }

  /** Reads the stored form; boosters that have run out are left out. */
  public void load(String stored, long now) {
    this.active.clear();
    if (stored == null || stored.isEmpty()) {
      return;
    }
    for (String part : stored.split(";")) {
      String[] fields = part.split(",", 4);
      if (fields.length < 3) {
        continue;
      }
      BoosterType type = BoosterType.byId(fields[0]);
      try {
        int level = Integer.parseInt(fields[1]);
        long expiresAt = Long.parseLong(fields[2]);
        if (type != null && expiresAt > now) {
          this.active.put(type, new Active(type, level, fields.length > 3 ? fields[3] : "",
              expiresAt));
        }
      } catch (NumberFormatException ignored) {
        // A broken entry is left out.
      }
    }
  }

  /**
   * The end time of "Läuft ab: 14.12. um 00:12 Uhr", or -1. Without a year the next such date is
   * meant (a date more than a day in the past is in the next year).
   */
  public static long parseExpiry(String line, long now, ZoneId zone) {
    Matcher matcher = EXPIRES.matcher(line);
    if (!matcher.find()) {
      return -1L;
    }
    try {
      int day = Integer.parseInt(matcher.group(1));
      int month = Integer.parseInt(matcher.group(2));
      int hour = Integer.parseInt(matcher.group(4));
      int minute = Integer.parseInt(matcher.group(5));
      ZonedDateTime current = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), zone);
      int year = current.getYear();
      if (matcher.group(3) != null) {
        year = Integer.parseInt(matcher.group(3));
        if (year < 100) {
          year += 2000;
        }
      }
      long time = LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant()
          .toEpochMilli();
      if (matcher.group(3) == null && time < now - 86_400_000L) {
        time = LocalDateTime.of(year + 1, month, day, hour, minute).atZone(zone).toInstant()
            .toEpochMilli();
      }
      return time;
    } catch (RuntimeException exception) {
      return -1L;
    }
  }

  /** The time of "Verbleibende Zeit: 3 Tage und 2 Stunden" in milliseconds, or -1. */
  public static long parseRemaining(String line) {
    Matcher matcher = REMAINING.matcher(line);
    if (!matcher.find()) {
      return -1L;
    }
    Matcher part = REMAINING_PART.matcher(matcher.group(1));
    long millis = 0L;
    boolean found = false;
    while (part.find()) {
      long value = Long.parseLong(part.group(1));
      String unit = part.group(2).toLowerCase();
      if (unit.startsWith("tag")) {
        millis += value * 86_400_000L;
      } else if (unit.startsWith("st")) {
        millis += value * 3_600_000L;
      } else if (unit.startsWith("min")) {
        millis += value * 60_000L;
      } else {
        millis += value * 1_000L;
      }
      found = true;
    }
    return found ? millis : -1L;
  }
}
