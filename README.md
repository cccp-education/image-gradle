# image-gradle

Image generation plugin for the CCCP workspace — image generation and derivatives
(article illustrations, Open Graph cards, thumbnails) behind a provider pool
(Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations, fal.ai opt-in).

- **Status:** image generation (`generateImage` + provenance sidecar), batch
  generation (`generateImages` from a JSON plan + manifest), derivatives
  (`deriveImage`) and free image sourcing (`sourceImage`: Openverse, Wikimedia,
  Unsplash, Pexels, Pixabay + attribution sidecar) — published as `0.0.2`,
  consumed by `bakery`; hardening v2 (IMG-9→IMG-11) landed after `0.0.2`.
- **License:** Apache 2.0
- **DAG:** N2 — consumed by `bakery`, `slider`, `capsule`, `document`.
- **Origin:** extraction of `bakery.image.*` (EPIC `BKY-ARTICLE-IMAGES`).
- **Sourcing guide (français):** `image-plugin/doc/SOURCING_IMAGES.adoc`.

## Architecture (article 0124 — independent plugin + consumer root)

```text
image-gradle/                  consumer root (dogfood)
├── settings.gradle.kts        no include / includeBuild
├── build.gradle.kts           applies education.cccp.image
├── gradle/libs.versions.toml  minimal catalog (plugin version)
└── image-plugin/              independent Gradle build
    ├── gradlew                its own wrapper
    ├── settings.gradle.kts    rootProject.name = "image-plugin"
    ├── build.gradle.kts       java-gradle-plugin + conventions + publishing
    ├── gradle/libs.versions.toml
    ├── src/                   plugin sources + tests
    └── .agents/               agent governance
```

The root never builds the plugin. To exercise the root:

```shell
cd image-plugin && ./gradlew publishToMavenLocal
cd .. && ./gradlew tasks
```

Sourcing d'une image libre (Openverse sans clé, ou Unsplash avec
`UNSPLASH_ACCESS_KEY` dans l'environnement) :

```shell
cd .. && ./gradlew sourceImage -Pimage.source.query="forest mountain"
```

Governance lives in `image-plugin/` (`AGENT.adoc`, `BACKLOG.adoc`,
`PROMPT_REPRISE.adoc`, `.agents/`).
