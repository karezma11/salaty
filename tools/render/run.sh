#!/bin/bash
# usage: run.sh <outdir> <MainClass.java> [-- args]
# Runs a main against the REAL Android view system (layoutlib of Android Studio), no emulator.
#   <outdir>  an outdir that check.sh has already filled (uses <outdir>/classes and <outdir>/args.txt)
#   main      any file, "package com.salah.app;" so it sees package-private classes; helper = Real.java
# REAL_SDK=30 = Build.VERSION.SDK_INT the app sees (default 35). REAL_VERBOSE=1 prints layoutlib warnings and framework logs.
set -e
SRC=$(cygpath -m "$(cd "$(dirname "$0")" && pwd)")   # tools/render
ROOT=$(cygpath -m "$(cd "$(dirname "$0")/../.." && pwd)")
HERE="$ROOT/build/render"; mkdir -p "$HERE"             # built helpers and unpacked resources (not in git)
OUT=$(cygpath -m "$1"); MAIN=$(cygpath -m "$2"); shift 2; [ "$1" = "--" ] && shift
APP="$ROOT/app"
STUDIO="C:/Program Files/Android/Android Studio"
JBR="$STUDIO/jbr/bin"
LL="$STUDIO/plugins/design-tools/resources/layoutlib"
G=$(cygpath -m "$HOME/.gradle/caches")
RJAR="$APP/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/release/processReleaseResources/R.jar"
[ -d "$OUT/classes" ] || { echo "run check.sh $OUT first"; exit 1; }
# javac leaves part of the classes behind when the app did not compile
LOST=$(sed 's#.*/##; s#\.java\r*$##' "$OUT/files.txt" | while read -r c; do [ -f "$OUT/classes/com/salah/app/$c.class" ] || echo "$c"; done)
[ -z "$LOST" ] || { echo "the app did not compile in $OUT, missing:" $LOST; exit 1; }

LIBS="$STUDIO/plugins/design-tools/lib/layoutlib.jar;$LL/data/layoutlib-extensions.jar"
for j in layoutlib-api libagp-version sdk-common android-base-common android-common kxml2-2.3.0; do LIBS="$LIBS;$STUDIO/plugins/android/lib/$j.jar"; done
LIBS="$LIBS;$STUDIO/lib/intellij.libraries.guava.jar;$STUDIO/lib/intellij.libraries.fastutil.jar"
LIBS="$LIBS;$(cygpath -m "$(find "$HOME"/.gradle/caches/modules-2 -name 'kotlin-stdlib-1.9*.jar' | head -1)")"
DEPS=$(sed -n 2p "$OUT/args.txt" | tr -d '"' | sed 's#[^;]*/android\.jar;##')
# plain jars the app needs only at run time (check.sh compiles without them)
for j in $(find "$HOME"/.gradle/caches/modules-2/files-2.1 -name "*.jar" | grep -E "/(core-common-2|concurrent-futures-1|listenablefuture-1|constraintlayout-core|kotlinx-coroutines-(android|core-jvm)|resourceinspection-annotation)[^/]*\.jar$" | grep -v sources); do DEPS="$DEPS;$(cygpath -m "$j")"; done

# helper classes, again only when they change
if [ ! -f "$HERE/bin/ok" ] || [ -n "$(find "$SRC/src" -name '*.java' -newer "$HERE/bin/ok")" ]; then
  rm -rf "$HERE/bin"; mkdir -p "$HERE/bin"
  "$JBR/javac" -nowarn -XDignore.symbol.file -encoding UTF-8 -proc:none -d "$HERE/bin" -cp "$LIBS;$DEPS" $(find "$SRC/src" -name '*.java') 2>&1 | grep -v "^Note:" || true
  [ -f "$HERE/bin/com/salah/app/Real.class" ] && touch "$HERE/bin/ok" || exit 1
fi

# framework + library resources as plain files, trimmed to what this app needs, once
if [ ! -d "$HERE/res" ]; then
  echo "first run: unpacking resources ..."
  "$JBR/java" -cp "$HERE/bin" com.salah.app.RealUnpack "$LL/data/framework_res.jar" "$G/8.9/transforms" "$HERE/res.$$"
  [ -d "$HERE/res" ] && rm -rf "$HERE/res.$$" || mv "$HERE/res.$$" "$HERE/res" # another run may have done it meanwhile
fi

M="$OUT/real-main"; rm -rf "$M"; mkdir -p "$M" "$OUT/real-data"
"$JBR/javac" -nowarn -XDignore.symbol.file -encoding UTF-8 -proc:none -d "$M" -cp "$LIBS;$HERE/bin;$OUT/classes;$DEPS" "$MAIN" 2>&1 | grep -v "^Note:" || true
NAME=$(basename "$MAIN" .java); PKG=$(sed -n 's/^package \(.*\);.*/\1./p' "$MAIN" | tr -d '\r' | head -1)
[ -f "$M/$(echo "$PKG" | tr . /)$NAME.class" ] || exit 1

# app resources: libraries first, the app last (it wins)
RES=""
for d in "$HERE"/res/libs/*; do RES="$RES$d;"; done
RES="$RES$APP/src/main/res"

cat > "$OUT/real-args.txt" <<ARGS
-cp
"$LIBS;$HERE/bin;$HERE/res/patched;$M;$OUT/classes;$DEPS"
-Dfile.encoding=UTF-8
-Dstdout.encoding=UTF-8
-Djava.awt.headless=true
-Xss8m
-Xmx2g
-XX:+UseSerialGC
-XX:TieredStopAtLevel=1
-Xshare:auto
--enable-native-access=ALL-UNNAMED
"-Dreal.layoutlib=$LL"
"-Dreal.fw=$HERE/res/fw"
"-Dreal.res=$RES"
"-Dreal.rjar=$RJAR"
"-Dreal.assets=$APP/src/main/assets"
"-Dreal.data=$OUT/real-data"
-Dreal.sdk=${REAL_SDK:-35}
-Dreal.verbose=$([ -n "$REAL_VERBOSE" ] && echo true || echo false)
ARGS
exec "$JBR/java" @"$OUT/real-args.txt" com.salah.app.RealMain "$PKG$NAME" "$@"
