package de.amando.opsuchtchat.core.widget;

import java.util.ArrayDeque;
import java.util.Deque;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.flattener.FlattenerListener;
import net.labymod.api.client.component.format.Style;
import net.labymod.api.client.component.format.Style.Merge.Strategy;
import net.labymod.api.client.render.font.ComponentRenderer;

/**
 * Finds the effective style (with click and hover events) of the text at an x position inside one
 * rendered chat line. Walks the line with the renderer's flattener, merges inherited styles and
 * adds up the width of every text piece.
 */
final class StyleLocator implements FlattenerListener {

  private final Deque<Style> stack = new ArrayDeque<>();
  private ComponentRenderer renderer;
  private Style current;
  private float position;
  private float target;
  private Style found;

  /**
   * @param line the rendered line
   * @param x    x position relative to the start of the line
   * @return the style of the text at that position, or {@code null} if there is no text there
   */
  Style find(Component line, float x) {
    if (x < 0.0F) {
      return null;
    }
    this.renderer = Laby.references().componentRenderer();
    this.stack.clear();
    this.current = Style.empty();
    this.position = 0.0F;
    this.target = x;
    this.found = null;
    this.renderer.getFlattener().flatten(line, this);
    Style result = this.found;
    this.found = null;
    this.current = null;
    this.stack.clear();
    return result;
  }

  @Override
  public void push(Component source) {
    this.stack.push(this.current);
    Style own = source.style();
    this.current = own == null ? this.current : own.merge(this.current, Strategy.IF_ABSENT_ON_TARGET);
  }

  @Override
  public void component(String text) {
    if (this.found != null || text == null || text.isEmpty()) {
      return;
    }
    float width = this.renderer.width(Component.text(text).style(this.current));
    if (this.target >= this.position && this.target < this.position + width) {
      this.found = this.current;
    }
    this.position += width;
  }

  @Override
  public void pop(Component source) {
    if (!this.stack.isEmpty()) {
      this.current = this.stack.pop();
    }
  }
}
