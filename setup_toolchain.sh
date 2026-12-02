#!/usr/bin/env bash
# 准备构建工具链：aapt2 / openjdk-17 / d8 / apksigner / android.jar
# 只支持 Termux(aarch64)。全部解包到 $HOME，不动系统目录。
set -e

PREFIX=${PREFIX:-/data/data/com.termux/files/usr}
BASE=https://ftp.fau.de/termux/termux-main/pool/main
TOOLHOME="$HOME/mcpack"
WORK="$(dirname "$0")/.toolchain-work"

echo "== 工具链目录: $TOOLHOME"
mkdir -p "$TOOLHOME" "$WORK"
cd "$WORK"

dl() {
  if [ ! -f "$1" ]; then
    echo "   下载 $1"
    curl -sSL --max-time 600 -o "$1" "$2"
  fi
}

# aapt2 与依赖
dl aapt2.deb      "$BASE/a/aapt2/aapt2_16.0.0.4-4_aarch64.deb"
dl fmt.deb        "$BASE/f/fmt/fmt_1%3A12.2.1_aarch64.deb"
dl abseil.deb     "$BASE/a/abseil-cpp/abseil-cpp_20260817.0_aarch64.deb"
dl protobuf.deb   "$BASE/libp/libprotobuf/libprotobuf_2%3A36.2-1_aarch64.deb"

# 运行时与 dex 工具
dl jdk.deb        "$BASE/o/openjdk-17/openjdk-17_17.0.21.1_aarch64.deb"
dl d8.deb         "$BASE/d/d8/d8_37.0.0_all.deb"
dl apksigner.deb  "$BASE/a/apksigner/apksigner_37.0.0_all.deb"

echo "== 解包 aapt2 与依赖"
mkdir -p root
for d in aapt2 fmt abseil protobuf; do
  dpkg-deb -x "$d.deb" root 2>/dev/null || true
done
cp -r root/data/data/com.termux/files/usr/* "$TOOLHOME/"

echo "== 解包 JDK"
mkdir -p "$HOME/jdkroot"
dpkg-deb -x jdk.deb "$HOME/jdkroot" 2>/dev/null || true

echo "== 解包 d8 / apksigner"
mkdir -p "$TOOLHOME/share/java" tmp-d8 tmp-sign
dpkg-deb -x d8.deb tmp-d8 2>/dev/null || true
dpkg-deb -x apksigner.deb tmp-sign 2>/dev/null || true
find tmp-d8 tmp-sign -name '*.jar' -exec cp {} "$TOOLHOME/share/java/" \;

echo "== 下载 android.jar (platform-36)"
if [ ! -f "$HOME/mcpack-sdk/android-36/android.jar" ]; then
  mkdir -p "$HOME/mcpack-sdk"
  dl platform-36.zip "https://dl.google.com/android/repository/platform-36_r01.zip"
  unzip -o -q platform-36.zip -d "$HOME/mcpack-sdk"
fi

echo "== 完成"
echo "   aapt2      : $TOOLHOME/bin/aapt2"
echo "   JDK        : $HOME/jdkroot/data/data/com.termux/files/usr/lib/jvm/java-17-openjdk"
echo "   android.jar: $HOME/mcpack-sdk/android-36/android.jar"
echo "现在可以运行: bash build.sh"
