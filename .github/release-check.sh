#!/usr/bin/env bash
# Builds the release with made-up ad IDs and a throwaway keystore, then checks the result.
set -euo pipefail
out=app/build/outputs

echo "== A release without the owner's values must stop with a clear message"
if ./gradlew packageRelease > /tmp/missing.log 2>&1; then echo "The release was built without ad IDs"; exit 1; fi
grep -A10 "The release build needs values" /tmp/missing.log

password=$(openssl rand -hex 16)
echo "::add-mask::$password"
export KEYSTORE_FILE=/tmp/throwaway.jks KEY_ALIAS=throwaway KEYSTORE_PASSWORD=$password KEY_PASSWORD=$password
keytool -genkeypair -keystore "$KEYSTORE_FILE" -alias throwaway -keyalg RSA -keysize 2048 -validity 2 \
  -storepass "$password" -keypass "$password" -dname "CN=Throwaway" 2> /dev/null
export ADMOB_APP_ID=ca-app-pub-0000000000000000~0000000000
for name in BANNER INTERSTITIAL REWARDED NATIVE APP_OPEN; do export "AD_$name=ca-app-pub-0000000000000000/0000000000"; done

.github/gradle.sh assembleRelease bundleRelease

apk=$out/apk/release/app-release.apk
aab=$out/bundle/release/app-release.aab
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
ls -l "$apk" "$aab"

echo "== Signature"
"$tools/apksigner" verify --print-certs "$apk" | head -2
jarsigner -verify "$aab" | grep "jar verified"

echo "== No Google sample ad ID"
for file in "$apk" "$aab"; do
  rm -rf /tmp/unpacked && mkdir /tmp/unpacked && unzip -q "$file" -d /tmp/unpacked
  if grep -rlaE "3940256099942544|$(printf '3940256099942544' | sed 's/./&\\x00/g')" /tmp/unpacked; then echo "Sample ad ID found in $file"; exit 1; fi
done
"$tools/aapt2" dump xmltree --file AndroidManifest.xml "$apk" > /tmp/manifest.txt
grep -A1 "APPLICATION_ID" /tmp/manifest.txt
if grep -q "debuggable.*true" /tmp/manifest.txt; then echo "The release is debuggable"; exit 1; fi
"$tools/aapt2" dump badging "$apk" | grep -E "^package|sdkVersion|targetSdk|uses-permission|^locales"

echo "== Baseline profile"
unzip -l "$apk" assets/dexopt/baseline.prof | tail -2

echo "== 16 KB pages"
"$tools/zipalign" -c -P 16 4 "$apk" && echo "zip alignment ok"
rm -rf /tmp/unpacked && mkdir /tmp/unpacked && unzip -q "$apk" -d /tmp/unpacked
find /tmp/unpacked/lib \( -path "*arm64-v8a*" -o -path "*x86_64*" \) -name "*.so" 2> /dev/null | while read -r library; do
  align=$(readelf -lW "$library" | awk '$1=="LOAD"{print $NF}' | sort -u | tr '\n' ' ')
  echo "$library $align"
  for value in $align; do (( value >= 16384 )) || { echo "Not aligned to 16 KB"; exit 1; }; done
done

echo "== Download size"
gh release download --repo google/bundletool --pattern 'bundletool-all-*.jar' --output /tmp/bundletool.jar --clobber
java -jar /tmp/bundletool.jar build-apks --bundle "$aab" --output /tmp/app.apks --ks "$KEYSTORE_FILE" --ks-key-alias throwaway \
  --ks-pass "pass:$password" --key-pass "pass:$password" --overwrite
java -jar /tmp/bundletool.jar get-size total --apks /tmp/app.apks --human-readable-sizes
largest=$(java -jar /tmp/bundletool.jar get-size total --apks /tmp/app.apks | tail -1 | tr -d '\r' | cut -d, -f2)
(( largest < 15000000 )) || { echo "Download is $largest bytes, above 15 MB"; exit 1; }
rm -f "$KEYSTORE_FILE"
echo "Release checks passed"
