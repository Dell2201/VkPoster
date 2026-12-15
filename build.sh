#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
umask 077
command -v java >/dev/null || { echo 'JDK 17 required'; exit 1; }
[[ -n ${ANDROID_HOME:-} || -f local.properties ]] || { echo 'Set ANDROID_HOME first'; exit 1; }
java scripts/Signing.java
sh gradlew :app:assembleRelease --console=plain
test -s app/build/outputs/apk/release/app-release.apk
echo "APK: $PWD/app/build/outputs/apk/release/app-release.apk"
