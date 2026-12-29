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

## Tâches

- `generateImage` — génération IA via le pool de providers (`image { prompt }`,
  `-Pimage.prompt=…`).
- `deriveImage` — dérivé non destructif (carte OG, miniature).
- `sourceImage` — **sourcing d'image libre** (Openverse, Wikimedia, Unsplash,
  Pexels, Pixabay) sans génération IA : DSL `image { sourceQuery; sourcePurpose;
  sourceBank; sourceBankOrder; sourceUnsplash* }`, CLI `-Pimage.source.query`,
  `-Pimage.source.purpose|bank|bankOrder|output|unsplash.*` ; normalisation
  dimensions/format + **sidecar d'attribution** `<nom>.attribution.json`
  (auteur, licence, URL licence, page source, profil auteur, location de
  tracking). Guide complet (français) : `doc/SOURCING_IMAGES.adoc`.

```shell
./gradlew publishToMavenLocal
cd .. && ./gradlew sourceImage -Pimage.source.query="forest mountain"
```

Unsplash utilise l'API officielle conforme (tracking `/photos/:id/download`
avant téléchargement, URL imgix paramétrée, attribution avec UTM, retry borné
429/5xx, 401 sans retry) ; la clé `UNSPLASH_ACCESS_KEY` est lue uniquement dans
l'environnement (absente → banque ignorée proprement).

## License

Apache 2.0.
