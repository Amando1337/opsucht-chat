package de.amando.opsuchtchat.core.chat;

/**
 * Fixed-size ring buffer for chat entries. Index 0 is the newest entry.
 */
public final class MessageBuffer {

  private ChatEntry[] entries;
  private int head;
  private int size;

  public MessageBuffer(int capacity) {
    this.entries = new ChatEntry[Math.max(1, capacity)];
  }

  public void add(ChatEntry entry) {
    this.head = (this.head + 1) % this.entries.length;
    this.entries[this.head] = entry;
    if (this.size < this.entries.length) {
      this.size++;
    }
  }

  /**
   * @param index 0 = newest
   * @return the entry, or {@code null} if out of range
   */
  public ChatEntry getNewest(int index) {
    if (index < 0 || index >= this.size) {
      return null;
    }
    int position = this.head - index;
    if (position < 0) {
      position += this.entries.length;
    }
    return this.entries[position];
  }

  public int size() {
    return this.size;
  }

  public int capacity() {
    return this.entries.length;
  }

  public void clear() {
    for (int i = 0; i < this.entries.length; i++) {
      this.entries[i] = null;
    }
    this.head = 0;
    this.size = 0;
  }

  /**
   * Removes every entry received up to {@code time} (the oldest ones, since entries are added in
   * order) and keeps the newer ones.
   *
   * @param time the receive time up to which entries go
   */
  public void removeUpTo(long time) {
    int keep = 0;
    while (keep < this.size && this.getNewest(keep).timestamp() > time) {
      keep++;
    }
    for (int i = keep; i < this.size; i++) {
      this.set(i, null);
    }
    this.size = keep;
  }

  /**
   * Removes one entry and keeps the order of the others.
   *
   * @return true if the entry was in the buffer
   */
  public boolean remove(ChatEntry entry) {
    int found = -1;
    for (int i = 0; i < this.size; i++) {
      if (this.getNewest(i) == entry) {
        found = i;
        break;
      }
    }
    if (found < 0) {
      return false;
    }
    // Move every newer entry one place back, then drop the newest slot.
    for (int i = found; i > 0; i--) {
      this.set(i, this.getNewest(i - 1));
    }
    this.entries[this.head] = null;
    this.head = this.head == 0 ? this.entries.length - 1 : this.head - 1;
    this.size--;
    return true;
  }

  private void set(int index, ChatEntry entry) {
    int position = this.head - index;
    if (position < 0) {
      position += this.entries.length;
    }
    this.entries[position] = entry;
  }

  /**
   * Changes the capacity and keeps the newest entries.
   */
  public void resize(int capacity) {
    capacity = Math.max(1, capacity);
    if (capacity == this.entries.length) {
      return;
    }

    int keep = Math.min(this.size, capacity);
    ChatEntry[] newEntries = new ChatEntry[capacity];
    // Oldest kept entry goes first, newest ends at index keep - 1.
    for (int i = 0; i < keep; i++) {
      newEntries[i] = this.getNewest(keep - 1 - i);
    }
    this.entries = newEntries;
    this.size = keep;
    this.head = keep == 0 ? 0 : keep - 1;
  }
}
