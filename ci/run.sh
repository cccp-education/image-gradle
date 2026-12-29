#!/usr/bin/env bash
# CI contract for image-gradle — the pipeline YAML is an adapter that delegates here.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT/image-plugin"

job="${1:-}"
case "$job" in
  fast)
    ./gradlew compileKotlin compileTestKotlin ktlintCheck --no-daemon --console=plain
    ;;
  test)
    # IMG-5: unit tests + functional TestKit + Cucumber BDD + ktlint.
    ./gradlew check --no-daemon --console=plain
    ;;
  *)
    printf 'unsupported job for image-gradle: %s\n' "${job:-<none>}" >&2
    printf 'supported: fast | test\n' >&2
    exit 2
    ;;
esac
