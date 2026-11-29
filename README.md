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
- Full Baritone 26.3 jar: `baritone-unoptimized-fabric-1.20.0.jar`

Do not use the API-only Baritone jar.

## Build

Pass the full Baritone jar path:

```bash
./gradlew clean build -PbaritoneJar=/path/to/baritone-unoptimized-fabric-1.20.0.jar
```

Windows:

```powershell
.\gradlew.bat clean build "-PbaritoneJar=C:\path\to\baritone-unoptimized-fabric-1.20.0.jar"
```

Output:

```text
build/libs/altoclef-0.19-26.3.jar
```

Jackson and MixinExtras are bundled. Baritone remains an external dependency.

## Run

Install Fabric Loader, Fabric API, Baritone, and the built Altoclef jar.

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
```

## License

Altoclef is MIT-licensed. Baritone is LGPL-3.0 and is not included. See `LICENSE`.
