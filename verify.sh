#!/usr/bin/env bash
set -eu
if [[ ${REQAL_COMPILER:-ecj} == javac ]]; then
  grep '  lib/' checksums.txt | sha256sum -c -
  compiler=(javac -source 8 -target 8)
else
  sha256sum -c checksums.txt
  compiler=(java -jar tools/ecj.jar -1.8)
fi
bash build.sh
"${compiler[@]}" -nowarn -proc:none -encoding UTF-8 -cp classes -d tests tests/*.java
for suite in Check Regression LanguageCheck FeatureCheck ReleaseCheck; do
  java -cp 'tests:classes:lib/*' "com.reqal.manager.$suite"
done
python3 tests/reconnect.py
