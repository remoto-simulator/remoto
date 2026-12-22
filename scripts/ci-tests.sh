#!/bin/sh
# The tests of the CI in parts that run at the same time, each on a machine of its own
# (.github/workflows/ci.yml, jobs build and portabilidade). Together, core-1, core-2, core-3, editor
# and resto run what ./mvnw -B verify runs, from the root of the repository:
#
#   sh scripts/ci-tests.sh core-1  # remoto-core: the classes of CORE_1
#   sh scripts/ci-tests.sh core-2  # remoto-core: the classes of CORE_2
#   sh scripts/ci-tests.sh core-3  # remoto-core: every other class
#   sh scripts/ci-tests.sh editor  # remoto-web: the two classes that sweep every screen of the editor
#   sh scripts/ci-tests.sh resto   # remoto-storage, remoto-web and remoto-cli, without those two
#   sh scripts/ci-tests.sh core    # the three parts of remoto-core at once, to run it by hand
#
# core-3 and resto run whatever the other lists do not name, so a new test class is never left out,
# and neither is one that was renamed: it only moves to them. The lists hold the longest classes, by
# the times of the CI of 2026-12-22, on Linux and on Windows; when a part takes much longer than the
# others, move a class. remoto-core runs its test classes in two JVMs at once (-DforkCount=2).
#
# "editor" and "resto" first install the parent pom and remoto-core in the local Maven repository
# without running their tests, so that the other modules build against the remoto-core of this commit.
set -eu

CORE_1=PersistentInwardCurrentBistabilityTest,TractToRenshawTest,LegacyEngineTest,SignalsOverTimeTest,RecruitmentOrderTest
CORE_2=PublicScenariosTest,NerveAndAfferentOptionsTest,SpindleResponseTest,HReflexDepressionTest,ConductionBlockScenariosTest,HillMuscleStabilityTest,RefractoryCeilingTest
EDITOR=EditorSaveTruthTest,IdleFieldsTest

# leave_out <classes separated by commas> <module>...: the file that surefire reads the exclusions
# from, in the target folder of each module. An exclusion of one's own takes the place of the default
# one, of the nested classes, so it is written again.
leave_out() {
  classes=$1
  shift
  for module in "$@"; do
    mkdir -p "$module/target"
    { echo '**/*$*'; echo "$classes" | tr ',' '\n' | sed 's|.*|**/&.java|'; } > "$module/target/ci-excludes.txt"
  done
}

case "${1:-}" in
  core)
    ./mvnw -B verify -pl remoto-core -DforkCount=2
    ;;
  core-1)
    ./mvnw -B verify -pl remoto-core -DforkCount=2 -Dtest="$CORE_1"
    ;;
  core-2)
    ./mvnw -B verify -pl remoto-core -DforkCount=2 -Dtest="$CORE_2"
    ;;
  core-3)
    leave_out "$CORE_1,$CORE_2" remoto-core
    ./mvnw -B verify -pl remoto-core -DforkCount=2 -Dsurefire.excludesFile=target/ci-excludes.txt
    ;;
  editor)
    ./mvnw -B -q install -pl .,remoto-core,remoto-storage -DskipTests
    ./mvnw -B verify -pl remoto-web -DforkCount=2 -Dtest="$EDITOR"
    ;;
  resto)
    ./mvnw -B -q install -pl .,remoto-core -DskipTests
    leave_out "$EDITOR" remoto-storage remoto-web remoto-cli
    ./mvnw -B verify -pl remoto-storage,remoto-web,remoto-cli -Dsurefire.excludesFile=target/ci-excludes.txt
    ;;
  *)
    echo "usage: sh scripts/ci-tests.sh core-1|core-2|core-3|editor|resto|core" >&2
    exit 2
    ;;
esac
