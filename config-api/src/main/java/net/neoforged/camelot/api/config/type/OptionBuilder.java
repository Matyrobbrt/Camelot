package net.neoforged.camelot.api.config.type;

import net.neoforged.camelot.api.config.ConfigManager;
import net.neoforged.camelot.api.config.ConfigOption;
import net.neoforged.camelot.api.config.impl.ConfigManagerImpl;
import net.neoforged.camelot.api.config.impl.ConfigOptionImpl;

public abstract class OptionBuilder<G, T, S extends OptionBuilder<G, T, S>> {
    protected final ConfigManager<G> manager;
    protected final String path, id;

    protected String name, description = "*No description provided*";

    protected T defaultValue;

    protected OptionBuilder(ConfigManager<G> manager, String path, String id) {
        this.manager = manager;
        this.path = path;
        this.id = id;

        this.name = id;
    }

    @SuppressWarnings("unchecked")
    protected S self() {
        return (S) this;
    }

    protected abstract OptionType<T> createType();

    public S setDisplayName(String name) {
        this.name = name;
        return self();
    }

    public S setDescription(String... desc) {
        this.description = String.join("\n", desc);
        return self();
    }

    public S setDefaultValue(T defaultValue) {
        this.defaultValue = defaultValue;
        return self();
    }

    public ConfigOption<G, T> register() {
        var man = (ConfigManagerImpl<G>) manager;
        var cfg = new ConfigOptionImpl<>(man, name, description, path.isBlank() ? id : path + "." + id, createType(), defaultValue);
        man.register(path, cfg);
        return cfg;
    }
}
