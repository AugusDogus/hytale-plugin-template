package com.example.templateplugin;

import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;

import javax.annotation.Nonnull;

public class TemplatePlugin extends JavaPlugin {

    public TemplatePlugin(@Nonnull JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        // Register commands, events, block states, etc.
        // getCommandRegistry().register(...);
        // getEventRegistry().register(...);
    }

    @Override
    protected void shutdown() {
        // Cleanup resources
    }
}
