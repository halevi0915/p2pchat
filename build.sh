#!/usr/bin/env bash
# Build helper for Linux / WSL - Usage: ./build.sh [libs|compile|test|console|gui|clean] [args]
#   gui runs the Swing GUI with Java for Windows (java.exe) started from WSL, so the window is a native Windows window.
#   Optional: JAVA_OPTS="..." ./build.sh gui alice   (extra JVM options)
# Windows users: use build.bat instead.
set -euo pipefail
cd "$(dirname "$0")"

GSON=lib/gson-2.11.0.jar
JUNIT=lib/junit-platform-console-standalone-1.11.4.jar
JAVA_OPTS="${JAVA_OPTS:-}"

libs() {
  mkdir -p lib
  curl -fL -o "$GSON"  https://repo1.maven.org/maven2/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar
  curl -fL -o "$JUNIT" https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.11.4/junit-platform-console-standalone-1.11.4.jar
}

need_libs() {
  if [ ! -f "$GSON" ] || [ ! -f "$JUNIT" ]; then
    echo "Libraries missing in lib/. Run: ./build.sh libs" >&2; exit 1
  fi
}

# Compiles into out/ without deleting anything first.
build() {
  mkdir -p out
  javac -encoding UTF-8 -cp "$GSON:$JUNIT" -d out $(find src test -name '*.java')
}

# Clean rebuild.
compile() {
  need_libs
  rm -rf out && mkdir out
  build
  echo "compiled OK"
}

# No "rm -rf out" here on purpose: a second instance (./build.sh gui bob) must not delete the
# classes a running first instance still has to load.
gui() {
  if ! command -v java.exe >/dev/null 2>&1; then
    echo "java.exe not found. Install Java 21+ on Windows (winget install Microsoft.OpenJDK.21), reopen the terminal, try again." >&2
    exit 1
  fi
  need_libs
  build
  local cp
  cp="$(wslpath -w out);$(wslpath -w "$GSON")"
  java.exe $JAVA_OPTS -cp "$cp" p2pchat.gui.GuiMain "$@"
}

case "${1:-compile}" in
  libs)    libs ;;
  compile) compile ;;
  test)    compile; java -jar "$JUNIT" execute --class-path "out:$GSON" --scan-class-path out --disable-banner ;;
  console) shift || true; compile; java -cp "out:$GSON" p2pchat.console.ConsoleMain "$@" ;;
  gui)     shift || true; gui "$@" ;;
  clean)   rm -rf out ;;
  *)       echo "usage: $0 [libs|compile|test|console|gui|clean] [args]" >&2; exit 1 ;;
esac
