> **This documentation is AI-generated.** Review the code and dependencies before use.

# Altoclef for Minecraft 26.3

An automated port of MiranCZ/Altoclef from Minecraft 1.21.1 Yarn to Minecraft 26.3 Mojmap/Fabric.

## Requirements

- Java 25 toolchain, Java 21 bytecode
- Gradle 9.8 via the included wrapper
- Fabric Loom 1.19.6
- Minecraft 26.3
- Fabric Loader 0.20.1
- Fabric API 0.167.0+26.3

Baritone 1.20.0 is bundled and does not need to be installed separately.

## Build

```bash
./gradlew clean build
```

Windows:

```powershell
.\gradlew.bat clean build
```

Output:

```text
build/libs/altoclef-0.19-26.3.jar
```

Jackson, MixinExtras, and Baritone are bundled into the output jar.

## Run

Install Fabric Loader, Fabric API, and the built Altoclef jar. Do not install a separate Baritone jar.

Start normally through the title screen and then enter a world. Quick-play world launch is not supported because it bypasses Altoclef initialization.

## Commands

The command prefix is `@`, not `/`. Commands are case-sensitive.

```text
@help
@status
@coords
@inventory
@get stone
@goto 100 64 100
@food 16
@meat 8
@equip iron_sword
@deposit
@follow <player-name>
@hero
@gamer
@pause
@unpause
@stop
@gamma 1.0
@reload_settings
```

## Layout

```text
src/          Java sources and resources
gradle/       Gradle wrapper
libs/         Vendored Baritone Maven repository
```

## License

Altoclef is MIT-licensed. The bundled Baritone 1.20.0 is LGPL-3.0; see
https://github.com/cabaletta/baritone/blob/v1.20.0/LICENSE.
