# image-plugin

Independent Gradle build for the `education.cccp.image` plugin — the image
generation plugin of the CCCP workspace (N2).

## Build

```shell
cd image-plugin
./gradlew compileKotlin compileTestKotlin   # local = build
./gradlew publishToMavenLocal               # needed by the consumer root
```

Tests run in CI only (`test`, `functionalTest`, `cucumberTest`, `check`).

## Layout (architecture 0124)

- this directory is a **complete, autonomous Gradle build** (own wrapper,
  settings, version catalog);
- the repo root is the **consumer root** (three-line build applying the plugin);
- governance lives here: `AGENT.adoc`, `BACKLOG.adoc`, `PROMPT_REPRISE.adoc`,
  `.agents/`.

## License

Apache 2.0.
