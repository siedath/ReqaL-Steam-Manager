#!/bin/bash
set -eu
B=$PWD/tools/android-15
A=$PWD/tools/android-35/android.jar
mkdir -p classes out
rm -rf out/* classes/com/reqal/session 
$B/aapt2 compile --dir res -o out/res.zip
$B/aapt2 link -A assets -I "$A" --manifest AndroidManifest.xml -o out/base.apk out/res.zip --java out
compiler=(java -jar tools/ecj.jar)
if [[ ${REQAL_COMPILER:-ecj} == javac ]]; then compiler=(javac); fi
"${compiler[@]}" -proc:none -source 1.8 -target 1.8 -encoding UTF-8 -cp "$A:$(echo lib/*.jar | tr " " ":")" -d classes src/*.java out/com/reqal/session/R.java
$B/d8 --lib "$A" --min-api 29 --output out classes/com/reqal/session/*.class lib/*.jar
(cd out; zip -q base.apk classes*.dex)
$B/zipalign -f 4 out/base.apk out/aligned.apk
VERSION=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml)
F="ReqaL-$VERSION.apk"
$B/apksigner sign --ks "${SIGNING_DIR:-.}/signer.p12" --ks-pass "file:${SIGNING_DIR:-.}/pass" --out "$F" out/aligned.apk
$B/apksigner verify --verbose "$F"
$B/aapt dump badging "$F"|head -16
sha256sum "$F"
