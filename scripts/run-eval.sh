#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

cd "${repo_root}"
mvn -q -pl modules/eval -am -DskipTests install
exec mvn -q -f modules/eval/pom.xml exec:java
