#!/bin/sh
# The tests of the CI in two parts that run at the same time (.github/workflows/ci.yml, jobs build
# and portabilidade). Together the two run what ./mvnw -B verify runs, from the root of the
# repository:
#
#   sh scripts/ci-tests.sh core    # remoto-core, its test classes in two JVMs at once
#   sh scripts/ci-tests.sh resto   # remoto-storage, remoto-web and remoto-cli
#
# "resto" first installs the parent pom and remoto-core in the local Maven repository without
# running their tests, so that the other modules build against the remoto-core of this commit.
set -eu

case "${1:-}" in
  core)
    ./mvnw -B verify -pl remoto-core -DforkCount=2
    ;;
  resto)
    ./mvnw -B -q install -pl .,remoto-core -DskipTests
    ./mvnw -B verify -pl remoto-storage,remoto-web,remoto-cli
    ;;
  *)
    echo "usage: sh scripts/ci-tests.sh core|resto" >&2
    exit 2
    ;;
esac
