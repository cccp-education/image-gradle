// Racine consommateur (article 0124) — dogfood natif du plugin `education.cccp.image`.
// Le build du plugin vit dans `image-plugin/` et se publie en local avant usage :
//   cd image-plugin && ./gradlew publishToMavenLocal && cd ..
plugins {
    alias(libs.plugins.image)
}

image {
    outputDir.set(providers.gradleProperty("image.outputDir").getOrElse("build/images"))
}
