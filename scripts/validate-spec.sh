#!/usr/bin/env bash
# Valida uma spec: scripts/validate-spec.sh 004 [--skip-e2e]. Detalhes em docs/specs/README.md.
exec node "$(dirname "$0")/validate-spec.mjs" "$@"
