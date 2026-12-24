#!/bin/bash
# usage: check.sh <outdir>   يترجم كل كود التطبيق (من غير Gradle) ويطلع الأخطاء
OUT="$1"; mkdir -p "$OUT"
P=$(cygpath -m "$(cd "$(dirname "$0")/../.." && pwd)"); H=$(cygpath -m "$HOME")
JAVA_HOME="$H/.jdks/jbr-21.0.11"
CP="$H/AppData/Local/Android/Sdk/platforms/android-34/android.jar"
CP="$CP;$P/app/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/release/processReleaseResources/R.jar"
for j in $(find "$HOME"/.gradle/caches/8.9/transforms -name "classes.jar" -path "*jars*"); do CP="$CP;$(cygpath -m "$j")"; done
for j in $(find "$HOME"/.gradle/caches/modules-2 -name "*.jar" | grep -E "annotation-(jvm-)?1|lifecycle-common|collection-(jvm-)?1|kotlin-stdlib-[0-9]" | grep -v sources); do CP="$CP;$(cygpath -m "$j")"; done
find "$P/app/src/main/java" -name "*.java" | sed 's/^\/c\//C:\//' > "$OUT/files.txt"
printf '%s\n' "-cp" "\"$CP\"" "-d" "\"$(cygpath -m "$OUT")/classes\"" "-encoding" "UTF-8" "--release" "11" "-nowarn" "-Xlint:-options" "-Xmaxerrs" "200" > "$OUT/args.txt"
sed -i '/^--release$/,/^11$/d' "$OUT/args.txt"; printf '%s\n' "-source" "11" "-target" "11" >> "$OUT/args.txt"
"$JAVA_HOME/bin/javac" @"$(cygpath -m "$OUT/args.txt")" @"$(cygpath -m "$OUT/files.txt")" 2>&1 | grep -v "^Note:\|^warning:" 
