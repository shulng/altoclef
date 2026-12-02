# Vendored Baritone

This directory is a minimal local Maven repository containing the full Fabric
build of Baritone 1.20.0 for Minecraft 26.3. Gradle resolves it as
`cabaletta:baritone-unoptimized-fabric:1.20.0`, and Fabric Loom nests it inside
the Altoclef jar.

- Source: https://github.com/cabaletta/baritone/tree/v1.20.0
- Release: https://github.com/cabaletta/baritone/releases/tag/v1.20.0
- Jar: `maven/cabaletta/baritone-unoptimized-fabric/1.20.0/baritone-unoptimized-fabric-1.20.0.jar`
- SHA-256: `7836A235F37339897425EC303B5C0D7F3CF9D99DBDAA1952240B5099AAFD8776`
- License: LGPL-3.0

Do not replace this with the API-only Baritone jar; Altoclef uses Baritone
internals in addition to the public API.
