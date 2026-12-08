package de.amando.opsuchtchat.core.tab;

import net.labymod.api.client.component.Component;
import net.labymod.api.client.gui.screen.widget.widgets.input.SwitchWidget.SwitchSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.TextFieldWidget.TextFieldSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.color.ColorPickerWidget.ColorPickerSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.dropdown.DropdownWidget.DropdownEntryTranslationPrefix;
import net.labymod.api.client.gui.screen.widget.widgets.input.dropdown.DropdownWidget.DropdownSetting;
import net.labymod.api.configuration.loader.Config;
import net.labymod.api.configuration.loader.property.ConfigProperty;
import net.labymod.api.configuration.settings.annotation.CustomTranslation;
import net.labymod.api.configuration.settings.type.list.ListSettingConfig;

/**
 * One persisted chat tab. Stored as an entry of the list in {@code OpsuchtChatConfig#tabs()}, so
 * LabyMod shows an editable list (add, remove, edit) in the addon settings.
 */
@CustomTranslation("opsuchtchat.settings.tab.")
public class TabConfig extends Config implements ListSettingConfig {

  @TextFieldSetting(maxLength = 24)
  private final ConfigProperty<String> name = new ConfigProperty<>("");

  @DropdownSetting
  @DropdownEntryTranslationPrefix("opsuchtchat.template")
  private final ConfigProperty<TabTemplate> template = new ConfigProperty<>(TabTemplate.ALL);

  @ColorPickerSetting
  private final ConfigProperty<Integer> color = new ConfigProperty<>(TabTemplate.ALL.getDefaultColor());

  @TextFieldSetting(maxLength = 256)
  private final ConfigProperty<String> includeRegex = new ConfigProperty<>("");

  @TextFieldSetting(maxLength = 256)
  private final ConfigProperty<String> excludeRegex = new ConfigProperty<>("");

  @TextFieldSetting(maxLength = 64)
  private final ConfigProperty<String> sendPrefix = new ConfigProperty<>("");

  @SwitchSetting
  private final ConfigProperty<Boolean> visible = new ConfigProperty<>(true);

  public TabConfig() {
  }

  public TabConfig(String name, TabTemplate template, int color) {
    this.name.set(name);
    this.template.set(template);
    this.color.set(color);
    this.sendPrefix.set(template.getDefaultSendPrefix());
  }

  public ConfigProperty<String> name() {
    return this.name;
  }

  public ConfigProperty<TabTemplate> template() {
    return this.template;
  }

  public ConfigProperty<Integer> color() {
    return this.color;
  }

  public ConfigProperty<String> includeRegex() {
    return this.includeRegex;
  }

  public ConfigProperty<String> excludeRegex() {
    return this.excludeRegex;
  }

  /**
   * Text put in front of a message sent while this tab is active (not in front of commands), for
   * example "/cc " for the clan chat. "{last}" stands for the last player of a private message.
   */
  public ConfigProperty<String> sendPrefix() {
    return this.sendPrefix;
  }

  public ConfigProperty<Boolean> visible() {
    return this.visible;
  }

  @Override
  public Component entryDisplayName() {
    String value = this.name.get();
    return value == null || value.isEmpty()
        ? Component.translatable("opsuchtchat.settings.tab.unnamed")
        : Component.text(value);
  }

  @Override
  public Component newEntryTitle() {
    return Component.translatable("opsuchtchat.settings.tab.newEntry");
  }
}
