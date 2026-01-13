# Hytale Plugin Template

A development template for creating Hytale server plugins.

## Quick Start

### Prerequisites

- **Java 21** - [Adoptium Temurin](https://adoptium.net/temurin/releases/?version=21)
- **Hytale Account** - Required for downloading server files
- **Windows or Linux** - macOS not yet supported by Hytale CLI

### Setup

```bash
# Download server (requires OAuth authentication)
./gradlew downloadServer

# Build your plugin
./gradlew shadowJar

# Run server with your plugin
./gradlew runServer
```

### Optional: Decompile for API Reference

```bash
# Decompile server JAR to browse the API (takes ~10 min, needs 12GB+ RAM)
./gradlew decompileServer
```

This creates `libs/hytale-server-sources/` with 15,000+ decompiled Java files you can browse for API reference.

## Documentation

See [DOCUMENTATION.md](DOCUMENTATION.md) for detailed information on the plugin API.

## Project Structure

```
my-plugin/
├── src/main/java/          # Your plugin code
├── src/main/resources/
│   └── manifest.json       # Plugin metadata
├── libs/
│   └── hytale-server.jar   # Server JAR for compilation (generated)
├── .hytale/                # Downloaded server files (gitignored)
└── run/                    # Server runtime directory (gitignored)
```

## Gradle Tasks

| Task | Description |
|------|-------------|
| `downloadServer` | Download Hytale server (requires OAuth) |
| `decompileServer` | Decompile server JAR for API reference (optional) |
| `shadowJar` | Build your plugin JAR |
| `runServer` | Build and run server with plugin |

## Resources

- [DOCUMENTATION.md](DOCUMENTATION.md) - Plugin API guide
- [Hytale Server Manual](https://hytale.com/server-manual)
- [Hytale Modding Strategy](https://hytale.com/news/2025/11/hytale-modding-strategy-and-status)
- [Example Plugin (Nitrado Query)](https://github.com/nitrado/hytale-plugin-query)

## License

MIT
