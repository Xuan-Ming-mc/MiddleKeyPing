# MiddleKeyPing

MiddleKeyPing is a client-side ping mod for Minecraft: Java Edition 1.20.1 using Fabric. Mark blocks, entities, dropped items, and items inside containers for other players running the mod to see.

## Installation

### Requirements

- Minecraft: Java Edition 1.20.1
- Fabric Loader 0.15.11 or newer
- Fabric API for Minecraft 1.20.1
- Java 17 or newer

### Install the mod

1. Install Fabric Loader for Minecraft 1.20.1 and add the matching Fabric API release.
2. Download the `MiddleKeyPing` JAR from the [Releases](https://github.com/Xuan-Ming-mc/MiddleKeyPing/releases) page.
3. Place the JAR in your Minecraft `mods` folder.
4. Launch the Fabric profile.

MiddleKeyPing is client-only and does not need to be installed on the server. Each player who wants to send or see markers must have the mod installed. Markers are relayed through public chat, so the server must allow the marker message to be sent and broadcast.

## Features and usage

- Press the middle mouse button while aiming at a block, entity, or dropped item within 128 blocks to send a marker.
- When the ping key shares a binding with vanilla pick block, one click performs both actions.
- Hold **Left Ctrl** while marking a block to display its persistent target outline in your UUID color.
- Open a container and middle-click an item in one of its slots to show teammates where to find it. Middle-click the same item in the same slot again to cancel the ping, even if the stack size has changed.
- Look for the item icon above the container alongside the sender's name and distance. A translucent gray background keeps the icon visible, and a separate arrow points toward the container when it's off-screen.
- Mark the same target again to remove it. A new marker replaces your previous marker, and removals are shared with teammates.
- Block markers remain at their world position. Directional indicators point toward both ordinary markers and highlighted blocks outside the current view.
- See highlighted blocks through walls and other blocks, with the full outline visible.
- Complex block shapes, including hoppers, keep one consistent sender color across the entire outline.
- Marked entities receive a colored client-side outline and a name and distance label while loaded.
- Marker colors are stable per player UUID. Each sender's newest marker replaces their previous marker.
- Markers in another dimension are hidden until you return to that dimension. Entity markers are removed when their target unloads.
- Press **H** to hide or show all markers, including entity outlines. Both key bindings can be changed under **Options → Controls → Key Binds → MiddleKeyPing**.

The marker is carried in a chat message. Players without MiddleKeyPing may see its relay code. Servers that block, alter, or do not broadcast the message cannot relay markers.

## Project structure and development

```text
MiddleKeyPing/
├── src/
│   ├── client/java/             # Client initialization, targeting, rendering, and mixins
│   ├── client/resources/        # Client mixin configuration
│   ├── main/resources/          # Mod metadata and language files
│   └── test/java/               # Unit tests
├── build.gradle                 # Fabric Loom and Java build configuration
├── gradle.properties            # Minecraft, Fabric, and mod versions
├── gradlew                      # Gradle wrapper for macOS/Linux
└── gradlew.bat                  # Gradle wrapper for Windows
```

Build the mod with Java 17 or newer using the included Gradle wrapper:

```shell
# Windows
gradlew.bat build

# macOS/Linux
./gradlew build
```

The mod JAR and matching `-sources.jar` are written to `build/libs/`.

## License

MiddleKeyPing is licensed under the MIT License. See [LICENSE](LICENSE) for the full text.
