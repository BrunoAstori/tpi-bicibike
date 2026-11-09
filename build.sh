#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

mvn -f commons/pom.xml clean install
