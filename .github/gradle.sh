#!/usr/bin/env bash
# Runs Gradle and tries again only when a repository answered "429 Too Many Requests".
for attempt in 1 2 3 4 5 6; do
  "${GRADLEW:-./gradlew}" "$@" 2>&1 | tee /tmp/gradle.log
  status=${PIPESTATUS[0]}
  [ "$status" -eq 0 ] && exit 0
  grep -q "Received status code 429\|status code 503" /tmp/gradle.log || exit "$status"
  echo "Repository limit reached, attempt $attempt. Waiting."
  sleep $((attempt * 20))
done
exit 1
