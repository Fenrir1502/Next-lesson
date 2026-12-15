#!/usr/bin/env bash
# Adds the widget code to the freshly generated Android project.
set -e
J=android/app/src/main/java/com/nextlesson/app
mkdir -p "$J"
cp native/java/*.java "$J/"
cp -r native/res/. android/app/src/main/res/
python3 - <<'PY'
p = 'android/app/src/main/AndroidManifest.xml'
s = open(p, encoding='utf-8').read()
add = open('native/receivers.xml', encoding='utf-8').read()
if 'NextLessonWidget' not in s:
    s = s.replace('</application>', add + '    </application>', 1)
open(p, 'w', encoding='utf-8').write(s)
PY
