# Hytale Plugin Development Guide

This document provides an overview of the Hytale plugin system for developers and AI assistants working with this codebase.

## Plugin Architecture

Hytale plugins are Java classes that extend `JavaPlugin` and are loaded by the server's `PluginManager`. The server uses a modular architecture where even core functionality (blocks, entities, world generation) is implemented as internal plugins.

### Plugin Lifecycle

```
Constructor → setup() → start() → [running] → shutdown()
```

1. **Constructor**: Called when the plugin JAR is loaded. Only call `super(init)`.
2. **setup()**: Register commands, events, block states, entities, etc.
3. **start()**: Called after all plugins are set up. Use for cross-plugin initialization.
4. **shutdown()**: Called when server stops. Clean up resources.

### Base Classes

```
PluginBase (abstract)
    └── JavaPlugin (for JAR-based plugins)
```

## Core APIs

### Accessing Server Systems

```java
// Get the server instance
HytaleServer server = HytaleServer.get();
server.getServerName();
server.getConfig().getMaxPlayers();

// Get the universe (world manager)
Universe universe = Universe.get();
universe.getDefaultWorld();
universe.getPlayerCount();
universe.getWorlds();

// Get the plugin manager
PluginManager manager = PluginManager.get();
manager.getPlugin(new PluginIdentifier("Group", "Name"));
manager.getPlugins();
```

### Plugin Registries

Each plugin has access to several registries via `PluginBase`:

```java
// Commands
getCommandRegistry().register(...);

// Events
getEventRegistry().register(...);

// Block states
getBlockStateRegistry().register(...);

// Entities
getEntityRegistry().register(...);

// Scheduled tasks
getTaskRegistry().register(...);

// Client features
getClientFeatureRegistry().register(...);

// Assets
getAssetRegistry().register(...);
```

### Logging

Hytale uses Google Flogger for logging:

```java
getLogger().at(Level.INFO).log("Message");
getLogger().at(Level.WARNING).log("Warning: %s", value);
getLogger().at(Level.SEVERE).withCause(exception).log("Error occurred");
```

### Configuration

Plugins can define typed configuration:

```java
public class MyPlugin extends JavaPlugin {
    private final Config<MyConfig> config;
    
    public MyPlugin(JavaPluginInit init) {
        super(init);
        this.config = withConfig(MyConfig.CODEC);
    }
}
```

Configuration files are stored in `<data-directory>/<plugin-name>/config.json`.

### Permissions

Plugins have a base permission derived from their group and name:

```java
String basePermission = getBasePermission(); // "group.pluginname"
```

### Data Directory

Each plugin gets a dedicated data directory:

```java
Path dataDir = getDataDirectory();
```

## manifest.json

The plugin manifest defines metadata and dependencies:

```json
{
  "Group": "YourGroup",
  "Name": "YourPlugin",
  "Version": "1.0.0",
  "Description": "Optional description",
  "Authors": [
    {
      "Name": "Author Name",
      "Email": "email@example.com",
      "Url": "https://example.com"
    }
  ],
  "Website": "https://github.com/...",
  "Main": "com.example.yourplugin.YourPlugin",
  "ServerVersion": "*",
  "Dependencies": {
    "OtherGroup:OtherPlugin": "*"
  },
  "OptionalDependencies": {},
  "LoadBefore": {},
  "DisabledByDefault": false,
  "IncludesAssetPack": false
}
```

### Required Fields
- `Name`: Plugin name
- `Main`: Fully qualified class name of your `JavaPlugin` subclass

### Optional Fields
- `Group`: Defaults to plugin name if not specified
- `Version`: Semantic version (e.g., "1.0.0")
- `ServerVersion`: Version constraint (use "*" for any)
- `Dependencies`: Map of `"Group:Name": "version-range"`
- `IncludesAssetPack`: Set to `true` if your JAR contains assets

## Built-in Server Modules

The server includes many internal plugins you can interact with:

| Module | Purpose |
|--------|---------|
| `Hytale:Universe` | World management |
| `Hytale:EntityModule` | Entity system |
| `Hytale:BlockModule` | Block system |
| `Hytale:BlockStateModule` | Block state management |
| `Hytale:ItemModule` | Item system |
| `Hytale:CommandMacro` | Command macros |
| `Hytale:ConsoleModule` | Server console |
| `Hytale:PermissionsModule` | Permission system |
| `Hytale:Crafting` | Crafting recipes |
| `Hytale:NPC` | NPC system |
| `Hytale:WorldGen` | World generation |
| `Hytale:Weather` | Weather system |
| `Hytale:Teleport` | Teleportation |

## Key Classes Reference

### Server Core
- `HytaleServer` - Main server instance
- `Universe` - World/universe management
- `PluginManager` - Plugin lifecycle management

### Plugin System
- `JavaPlugin` - Base class for plugins
- `JavaPluginInit` - Initialization data passed to constructor
- `PluginManifest` - Parsed manifest.json data
- `PluginIdentifier` - Group:Name identifier
- `PluginState` - NONE, SETUP, START, ENABLED, SHUTDOWN, DISABLED

### Registries
- `CommandRegistry` - Command registration
- `EventRegistry` - Event listener registration
- `BlockStateRegistry` - Block state registration
- `EntityRegistry` - Entity type registration
- `TaskRegistry` - Scheduled task registration

### Logging
- `HytaleLogger` - Flogger-based logger

### Utilities
- `ManifestUtil` - Server version info
- `ProtocolSettings` - Protocol version/hash

## Example: Accessing Another Plugin

```java
@Override
protected void setup() {
    var plugin = PluginManager.get().getPlugin(
        new PluginIdentifier("Nitrado", "WebServer")
    );
    
    if (plugin instanceof WebServerPlugin webServer) {
        // Use the web server plugin
    }
}
```

## Example: Registering a Command

Based on decompiled sources, commands use the `CommandRegistry`:

```java
@Override
protected void setup() {
    getCommandRegistry().register(...);
}
```

## Development Tips

1. **Explore the decompiled sources** in `libs/hytale-server-sources/` to understand available APIs
2. **Check built-in plugins** for patterns - they're in `com.hypixel.hytale.server.core.modules`
3. **Use `PluginManager.get().getPlugins()`** to see all loaded plugins at runtime
4. **The server console** supports `/plugins` to list loaded plugins

## File Locations

| Path | Purpose |
|------|---------|
| `libs/hytale-server.jar` | Server JAR for compilation |
| `libs/hytale-server-sources/` | Decompiled Java sources |
| `.hytale/game/` | Downloaded server files |
| `.hytale/game/Assets.zip` | Game assets (3.5GB) |
| `run/` | Server runtime directory |
| `run/mods/` | Where plugin JARs are loaded from |
| `run/logs/` | Server logs |

## External Resources

- [Hytale Server Manual](https://hytale.com/server-manual) - Official documentation
- [Hytale Modding Strategy](https://hytale.com/news/2025/11/hytale-modding-strategy-and-status) - Modding roadmap
- [Nitrado Query Plugin](https://github.com/nitrado/hytale-plugin-query) - Real-world example
- [Nitrado WebServer Plugin](https://github.com/nitrado/hytale-plugin-webserver) - HTTP server plugin
