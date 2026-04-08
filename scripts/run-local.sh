#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

cd "${repo_root}"
mvn -pl modules/app -am -DskipTests package

app_jar="$(find modules/app/target -maxdepth 1 -type f -name 'store-assistant-app-*.jar' ! -name '*.original' | head -n 1)"

if [ -z "${app_jar}" ]; then
  echo "Unable to locate the packaged application jar in modules/app/target"
  exit 1
fi

exec java -jar "${app_jar}"
