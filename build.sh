#!/data/data/com.dsharnessmobile.shell/files/usr/bin/bash
# 材质包转换器 APK 构建脚本（纯 Termux，无 Android SDK/Gradle）
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
APP="$HERE/app"
OUT="$HERE/build"
PREFIX=/data/data/com.dsharnessmobile.shell/files/usr
JH="$HOME/jdkroot/data/data/com.termux/files/usr/lib/jvm/java-17-openjdk"
export LD_LIBRARY_PATH="$JH/lib:$JH/lib/jli:$PREFIX/lib:$HOME/mcpack/lib"
JAVA="$JH/bin/java"
JAVAC="$JH/bin/javac"
KEYTOOL="$JH/bin/keytool"
AAPT2="$HOME/mcpack/bin/aapt2"
D8="$HOME/mcpack/share/java/d8.jar"
APKSIGNER="$HOME/mcpack/share/java/apksigner.jar"
ANDROID_JAR="$HOME/mcpack-sdk/android-36/android.jar"

echo "== 清理"
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/gen"

echo "== 生成签名密钥"
if [ ! -f "$HERE/debug.keystore" ]; then
  "$KEYTOOL" -genkeypair -keystore "$HERE/debug.keystore" -alias debug \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass android -keypass android \
    -dname "CN=MC Pack Converter, OU=Debug, O=Local, L=Local, ST=Local, C=CN" >/dev/null 2>&1
fi

echo "== 编译资源"
if [ -d "$APP/res" ]; then
  "$AAPT2" compile --dir "$APP/res" -o "$OUT/res.zip"
fi

echo "== 链接资源（同时生成 R.java）"
if [ -f "$OUT/res.zip" ]; then
  "$AAPT2" link -o "$OUT/unsigned.apk" -I "$ANDROID_JAR" \
    --manifest "$APP/AndroidManifest.xml" --java "$OUT/gen" "$OUT/res.zip"
else
  "$AAPT2" link -o "$OUT/unsigned.apk" -I "$ANDROID_JAR" \
    --manifest "$APP/AndroidManifest.xml" --java "$OUT/gen"
fi

echo "== 编译 Java"
"$JAVAC" -source 8 -target 8 -encoding UTF-8 -classpath "$ANDROID_JAR" \
  -d "$OUT/classes" $(find "$APP/src" "$OUT/gen" -name "*.java")

echo "== 转 dex"
"$JAVA" -cp "$D8" com.android.tools.r8.D8 --lib "$ANDROID_JAR" --min-api 26 \
  --output "$OUT/dex" $(find "$OUT/classes" -name "*.class")

echo "== 打包 dex"
(cd "$OUT/dex" && zip -q "$OUT/unsigned.apk" classes.dex)

echo "== 签名"
"$JAVA" -jar "$APKSIGNER" sign \
  --ks "$HERE/debug.keystore" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/app.apk" "$OUT/unsigned.apk"

echo "== 完成"
ls -la "$OUT/app.apk"
