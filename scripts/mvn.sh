#!/usr/bin/env bash
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MVN="${ROOT}/.tools/apache-maven-3.9.6/bin/mvn"
if [ ! -x "$MVN" ]; then
  echo "Portable Maven missing. Run: cd .tools && curl -fsSL -o maven.tgz https://archive.apache.org/dist/maven/maven-3/3.9.6/binaries/apache-maven-3.9.6-bin.tar.gz && tar xf maven.tgz" >&2
  exit 1
fi
exec "$MVN" "$@"