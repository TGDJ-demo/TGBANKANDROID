#!/usr/bin/env bash
set -euo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo_root="$(cd "$script_dir/.." && pwd)"
env_file="${TESTGRID_ENV_FILE:-$script_dir/.env}"

if [[ -f "$env_file" ]]; then
  set -a
  . "$env_file"
  set +a
fi

if [[ -z "${TESTGRID_USER_TOKEN:-}" || -z "${TESTGRID_SESSION_COOKIE:-}" ]]; then
  printf 'Set TESTGRID_USER_TOKEN and TESTGRID_SESSION_COOKIE in %s or the environment.\n' \
    "$env_file" >&2
  exit 2
fi

cd "$repo_root"
exec mvn -f appium-tests/pom.xml test
