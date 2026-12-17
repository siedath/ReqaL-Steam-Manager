#!/usr/bin/env bash
set -eu
sha256sum -c checksums.txt
bash build.sh
java -jar tools/ecj.jar -nowarn -proc:none -1.8 -cp classes -d tests tests/*.java
for suite in Check Regression; do
  java -cp 'tests:classes:lib/*' "com.reqal.session.$suite"
done
python3 tests/reconnect.py
