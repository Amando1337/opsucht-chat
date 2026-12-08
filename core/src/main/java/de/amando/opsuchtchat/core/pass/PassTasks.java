package de.amando.opsuchtchat.core.pass;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pass tasks (/pass) from the boss bars at the top of the screen: "Spawner abbauen - 3
 * verbleibend". Remembers the last state of every bar, only in memory, and tells when a task is
 * done:
 * <ul>
 *   <li>its count reaches 0, or its text says so ("abgeschlossen", "geschafft", a check mark),</li>
 *   <li>its bar shows another task or starts over with a higher count right after it was nearly
 *       done,</li>
 *   <li>its bar goes away right after it was nearly done.</li>
 * </ul>
 * "Nearly done" is a count of {@link #FEW_LEFT} or less, or a bar filled to
 * {@link #NEARLY_FULL} or more. All bars going away at once is a world change, not a task.
 *
 * <p>Pure Java, so the filter check in the test sources can use it.</p>
 */
public final class PassTasks {

  /** A count this small is nearly done. */
  public static final int FEW_LEFT = 5;

  /** ... or this share of the count the bar showed first (big tasks go down fast). */
  public static final float NEARLY_DONE_SHARE = 0.02F;

  /** A bar filled this far is nearly done. */
  public static final float NEARLY_FULL = 0.9F;

  private static final Pattern TASK = Pattern.compile(
      "^\\s*(.+?)\\s*[-–—:]\\s*([\\d.,]+)\\s*(verbleibend|übrig)\\b.*$",
      Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

  private static final Pattern DONE = Pattern.compile(
      "(?iu)(abgeschlossen|geschafft|erledigt|fertig|vollendet|completed|✔|✓|☑)");

  private final Map<String, State> bars = new HashMap<>();

  /** One boss bar as shown now. */
  public record Bar(String id, String text, float progress) {
  }

  /**
   * The task of a boss bar text, or {@code null} if it is no pass task.
   *
   * @param barText the plain text of the boss bar
   * @return the name and count
   */
  public static Task parse(String barText) {
    if (barText == null) {
      return null;
    }
    Matcher matcher = TASK.matcher(barText);
    if (!matcher.matches()) {
      return null;
    }
    String digits = matcher.group(2).replace(".", "").replace(",", "");
    try {
      return new Task(matcher.group(1).trim(), Integer.parseInt(digits));
    } catch (NumberFormatException exception) {
      return null;
    }
  }

  /**
   * Reads the current boss bars, given as texts only (each its own bar, no progress known).
   *
   * @param barTexts the plain texts of all boss bars shown now
   * @param now      the current time
   * @return the names of the tasks that were just finished, in order
   */
  public List<String> update(Collection<String> barTexts, long now) {
    List<Bar> bars = new ArrayList<>();
    for (String text : barTexts) {
      Task task = parse(text);
      bars.add(new Bar(task == null ? text : task.name, text, -1.0F));
    }
    return this.updateBars(bars, now);
  }

  /**
   * Reads the current boss bars.
   *
   * @param current all boss bars shown now
   * @param now     the current time
   * @return the names of the tasks that were just finished, in order
   */
  public List<String> updateBars(Collection<Bar> current, long now) {
    List<String> done = new ArrayList<>();
    Map<String, Bar> byId = new HashMap<>();
    for (Bar bar : current) {
      if (bar.id() != null) {
        byId.put(bar.id(), bar);
      }
    }

    // Bars that went away: done if they were nearly done. All of them at once: world change.
    boolean allGone = byId.isEmpty() && this.bars.size() > 1;
    // A task whose bar was only replaced by a new one (another id) is still there.
    Set<String> shownTasks = new HashSet<>();
    for (Bar bar : byId.values()) {
      Task task = parse(bar.text());
      if (task != null) {
        shownTasks.add(task.name.toLowerCase(Locale.ROOT));
      }
    }
    Map<String, State> moved = new HashMap<>();
    Iterator<Map.Entry<String, State>> iterator = this.bars.entrySet().iterator();
    while (iterator.hasNext()) {
      Map.Entry<String, State> known = iterator.next();
      if (byId.containsKey(known.getKey())) {
        continue;
      }
      State state = known.getValue();
      if (state.task != null && shownTasks.contains(state.task.name.toLowerCase(Locale.ROOT))) {
        moved.put(state.task.name.toLowerCase(Locale.ROOT), state);
      } else if (!allGone && state.task != null && !state.reported && state.nearlyDone()) {
        done.add(state.task.name);
      }
      iterator.remove();
    }

    for (Bar bar : byId.values()) {
      Task task = parse(bar.text());
      State known = this.bars.get(bar.id());
      if (known == null && task != null) {
        // Same task on a new bar: carries on with what was known.
        known = moved.get(task.name.toLowerCase(Locale.ROOT));
      }
      State next = new State(task, bar.progress(), false);
      if (known != null && task != null && known.task != null
          && task.name.equalsIgnoreCase(known.task.name)) {
        next.startCount = Math.max(known.startCount, task.remaining);
      }
      if (known == null) {
        // New bar: remember it, never report it (it may already be done).
        next.reported = task != null && task.remaining == 0 || isDoneText(bar.text());
        this.bars.put(bar.id(), next);
        continue;
      }
      next.reported = known.reported;
      if (!known.reported && known.task != null) {
        boolean finished;
        if (task == null) {
          // The bar of the task now says something else: done if it says so or was nearly done.
          finished = isDoneText(bar.text()) || known.nearlyDone();
        } else if (!task.name.equalsIgnoreCase(known.task.name)) {
          // The bar shows the next task.
          finished = known.nearlyDone();
          next.reported = false;
        } else if (task.remaining == 0) {
          finished = true;
        } else {
          // Same task starting over (next stage) with a higher count.
          finished = task.remaining > known.task.remaining && known.nearlyDone();
        }
        if (finished) {
          done.add(known.task.name);
          next.reported = task == null || task.name.equalsIgnoreCase(known.task.name)
              && task.remaining == 0;
        }
      } else if (known.reported && task != null && task.remaining > 0) {
        // A new round of the task: report it again when it is done.
        next.reported = false;
      }
      this.bars.put(bar.id(), next);
    }
    return done;
  }

  /** Forgets every task (left the server or changed the world): nothing is reported. */
  public void clear() {
    this.bars.clear();
  }

  private static boolean isDoneText(String text) {
    return text != null && DONE.matcher(text).find();
  }

  private static final class State {

    private final Task task;
    private final float progress;
    private boolean reported;
    /** The highest count seen for this task, to judge "nearly done" for big tasks (3000 wood). */
    private int startCount;

    State(Task task, float progress, boolean reported) {
      this.task = task;
      this.progress = progress;
      this.reported = reported;
      this.startCount = task == null ? 0 : task.remaining;
    }

    boolean nearlyDone() {
      if (this.task == null || this.task.remaining <= 0) {
        return false;
      }
      int few = Math.max(FEW_LEFT, Math.round(this.startCount * NEARLY_DONE_SHARE));
      return this.task.remaining <= few || this.progress >= NEARLY_FULL;
    }
  }

  /** A pass task with its remaining count. */
  public static final class Task {

    private final String name;
    private final int remaining;

    Task(String name, int remaining) {
      this.name = name;
      this.remaining = remaining;
    }

    public String name() {
      return this.name;
    }

    public int remaining() {
      return this.remaining;
    }
  }
}
