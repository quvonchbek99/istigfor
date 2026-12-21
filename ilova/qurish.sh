#!/bin/sh
# Android ilovasini yig‘ish: AAB (Google Play uchun) va APK (to‘g‘ridan-to‘g‘ri o‘rnatish uchun).
#
# Kerak: JDK 17+ (JAVA_HOME), Android SDK (ANDROID_HOME, platforms;android-36, build-tools;36.0.0)
# va imzo kaliti (repoda yo‘q, alohida saqlanadi):
#   KALIT_FAYL=/yo‘l/istigfor-kalit.jks KALIT_PAROL=... sh ilova/qurish.sh
#
# Natija repo ildiziga yoziladi: istigfor.aab va istigfor.apk
set -e
cd "$(dirname "$0")"

# Sayt fayllari ilova ichiga (assets) ko‘chiriladi: ilova shu nusxani telefonning o‘zida ochadi
ASSETS=app/src/main/assets
rm -rf "$ASSETS"
mkdir -p "$ASSETS"
cp ../index.html ../bulut.js veb/kochirish.html "$ASSETS"/

./gradlew --no-daemon clean bundleRelease assembleRelease

cp app/build/outputs/bundle/release/app-release.aab ../istigfor.aab
cp app/build/outputs/apk/release/app-release.apk ../istigfor.apk
echo "Tayyor: istigfor.aab (Google Play uchun) va istigfor.apk"
