# Changelog

All notable changes to `image-gradle` are documented in this file.

The format is based on [Keep a Changelog 1.1.0](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.0.3] - 2027-01-02

### Fixed (IMG-9 hardening v2)

- Removed the non-functional `WEBP` output format (no JDK ImageIO codec).
- Preserved alpha when deriving PNG images (`TYPE_INT_ARGB` for alpha sources).
- Reported actual image dimensions/format from provider bytes via `ImageInspector`
  (with content-type/request fallback for undecodable bytes).
- Wired D14: `GenerateImageTask` writes a provenance sidecar
  (`<output>.provenance.json`) with provider, model, `ImageCacheKey.forRequest`
  cache key, actual dimensions and seed.
- Removed the duplicated `Content-Type` header sent by the fal.ai provider.
- Unified bank HTTP transport: all five banks use `ImageBankHttp` retry
  (429/5xx and `IOException`), bounded download size (25 MB) and content-type check.
- Aligned licence policy with B5/U4: `CC_BY_ND`/NoDerivatives rejected by default,
  per-bank `licensePolicy` merged by `ImageSourcer`, Unsplash requires attribution.
- Declared attribution and provenance sidecars as optional `@OutputFile` outputs.
- Added optional provenance/attribution CLI paths and removed the unused
  `kotlin-gradle-plugin` implementation dependency.

### Added (IMG-11 partial, session 028)

- Provider/bank credential env overrides via `image { providerEnv; bankEnv }`
  and CLI `-Pimage.provider.env.<id>=<ENV>` / `-Pimage.bank.env.<id>=<ENV>`.
- Source search options: `sourcePage`, `sourceLanguage`, `sourceMinWidth`,
  `sourceMinHeight` (+ CLI `-Pimage.source.page/language/minWidth/minHeight`);
  banks propagate page/language, `ImageSourcer` filters minimum resolution
  (defaults preserve behavior), source output hash includes the new options.

### Added (IMG-11 partial, session 027)

- Batch generation task `generateImages` from a JSON plan
  (`ImagePlan`/`ImagePlanEntry`): entries with `id`, `prompt`, optional
  `purpose`/`format`/`width`/`height`/`seed`; writes `<id>.<ext>` and
  `<id>.provenance.json`, skips existing outputs unless `force=true`, shares the
  persistent daily budget, and writes a JSON manifest
  (`generated`/`skipped`/`entries[]`).
- Shared `ImageSpecs` purpose/format parsers and `ImageProvenance` sidecar
  writer; `ImageExtension.planFile`/`planForce` and CLI `-Pimage.plan.file`,
  `-Pimage.plan.force`, `-Pimage.plan.manifest`.

### Added (IMG-10 partial, session 026)

- `AttributionSidecar` (`serialize`/`parse`/`validate`) shared by
  `SourceImageTask` and the new `verifyImageAttribution` task
  (`VerifyImageAttributionTask`, group `verification`, `-Pimage.verify.dir`,
  default `outputDir`): audits attribution sidecars recursively, checks required
  fields per licence and the matching image file, fails with an actionable list.
- Generated-image provenance sidecar now marks `synthetic: true`.

### Added (IMG-14 partial, session 025)

- `ImageCostTier` (`FREE`/`PAID`) exposed as `ImageProvider.costTier`
  (`fal` is `PAID`), reported in the provenance sidecar.
- Persistent daily image budget: `ImageBudgetStore` port,
  `FileImageBudgetStore` (`yyyy-MM-dd=used`, resets on a new day), and
  `GenerateImageTask.budgetFile` (`@OutputFile` optional, CLI `-Pimage.budgetFile`,
  DSL `image { budgetFile }`, default `<outputDir>/image-budget.json`).
- `ImageGenerator.generateWithOutcome` returning ordered `GenerationAttempt`s;
  provenance sidecar enriched with `costTier`, `budgetUsed`, `budgetRemaining`
  and `attempts[]`.

### Added (IMG-11 / IMG-15 partial, session 024)

- Provider/bank configuration DSL: `providerModels`, `providerBaseUrls`,
  `bankBaseUrls`, `httpTimeoutSeconds`, `retryMaxAttempts`,
  `retryBaseDelayMillis`, and `allowPaid` (paid providers such as fal are
  excluded unless explicitly allowed; CLI flags `-Pimage.allowPaid`,
  `-Pimage.httpTimeoutSeconds`, `-Pimage.retryMaxAttempts`,
  `-Pimage.retryBaseDelayMillis`).
- Sourcing licence DSL/CLI (`sourceCommercialUse`, `sourceAttributionAllowed`,
  `sourceAttributionRequired`, `sourceAllowNoDerivatives` and
  `-Pimage.source.license.*`).
- HTTP scheme validation (`http`/`https` only) and Wikimedia `filetype:bitmap`
  filter.
- Functional TestKit coverage with local HTTP stubs for `generateImage`
  (provider base URL + provenance sidecar) and `sourceImage` (bank base URL +
  attribution sidecar).

### Changed

- Re-pinned workspace catalogue to 0.0.281 and conventions workspace plugin to 0.0.62; locks refreshed.
- Durable activation of `verifyNoGuardDuplication` guard.
- Durable activation of `verifyWorkspaceBomPin` and `verifyCentralPortalCentralized` guards.
- Adoption of the `education.cccp.build.components.plugin` convention facade
  (CNV-27 rollout): `gradle-plugin`, `publishing`, `quality`, `lint`, `kover`
  and `hygiene` are composed through a single plugin id; `functional-test` and
  `cucumber` remain explicit opt-ins.

### Added

- Adoption of the `education.cccp.build.hygiene` convention (CNV-HYG-3 rollout)
  via conditional `includeBuild` source substitution, `CHANGELOG.md` validation
  and SHA-pinned GitHub Actions.
- Composite action `.github/actions/checkout-conventions-source`.

### Validation

- Local gates: `compileKotlin compileTestKotlin ktlintCheck validatePlugins --offline`
  and `verifyActionsPinned verifyChangelogEntry verifyEvals --offline` green.
- CI proof: manual `test.yml` run documented in the session report.
