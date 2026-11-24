#!/usr/bin/env bash
# Build helper for Linux - Usage: ./build.sh [libs|compile|test|console|clean] [args]
set -euo pipefail
cd "$(dirname "$0")"

GSON=lib/gson-2.11.0.jar
JUNIT=lib/junit-platform-console-standalone-1.11.4.jar

libs() {
  mkdir -p lib
  curl -fL -o "$GSON"  https://repo1.maven.org/maven2/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar
  curl -fL -o "$JUNIT" https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.11.4/junit-platform-console-standalone-1.11.4.jar
}

compile() {
  if [ ! -f "$GSON" ] || [ ! -f "$JUNIT" ]; then
    echo "Libraries missing in lib/. Run: ./build.sh libs" >&2; exit 1
  fi
  rm -rf out && mkdir out
  javac -encoding UTF-8 -cp "$GSON:$JUNIT" -d out $(find src test -name '*.java')
  echo "compiled OK"
}

case "${1:-compile}" in
  libs)    libs ;;
  compile) compile ;;
  test)    compile; java -jar "$JUNIT" execute --class-path "out:$GSON" --scan-class-path out --disable-banner ;;
  console) shift || true; compile; java -cp "out:$GSON" p2pchat.console.ConsoleMain "$@" ;;
  clean)   rm -rf out ;;
  *)       echo "usage: $0 [libs|compile|test|console|clean] [args]" >&2; exit 1 ;;
esac