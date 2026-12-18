#!/usr/bin/env bash
# Retry Gradle only when dependency resolution is rate-limited by Maven Central.
# Retrying other failures can hide real build errors, so they fail immediately.
set -uo pipefail

if [ "$#" -eq 0 ]; then
  echo "Usage: gradle_retry.sh <gradle command> [args...]" >&2
  exit 2
fi

max_attempts="${GRADLE_RETRY_ATTEMPTS:-3}"
log_file="$(mktemp)"
trap 'rm -f "$log_file"' EXIT

for ((attempt = 1; attempt <= max_attempts; attempt++)); do
  : > "$log_file"
  echo "Gradle build attempt ${attempt}/${max_attempts}..."
  "$@" 2>&1 | tee "$log_file"
  status=${PIPESTATUS[0]}

  if [ "$status" -eq 0 ]; then
    exit 0
  fi

  if ! grep -Eiq 'HTTP[[:space:]]*429|status code 429|Too Many Requests' "$log_file"; then
    echo "Gradle failed for a reason other than HTTP 429; not retrying." >&2
    exit "$status"
  fi

  if [ "$attempt" -eq "$max_attempts" ]; then
    echo "Gradle dependency resolution remained rate-limited after ${max_attempts} attempts." >&2
    exit "$status"
  fi

  delay=$((15 * attempt))
  echo "Maven Central returned HTTP 429. Retrying in ${delay}s after allowing the dependency cache to retain successful downloads..." >&2
  sleep "$delay"
done
