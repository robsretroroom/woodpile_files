#!/usr/bin/env bash
# Builds the very libarchive the app uses (libarchive-android v1.1.7) for the computer the tests run on, so the archive
# tests unpack real files with the real code. Usage: tools/host-libarchive.sh <folder>. Needs cmake, gcc, a JDK and the
# headers of zlib, bzip2, xz, zstd, lz4 and OpenSSL. GitHub keeps the result (see build.yml); it is built again when this file changes.
set -euo pipefail
OUT="${1:?folder}"; VERSION=v1.1.7
[ -f "$OUT/libarchive-jni.so" ] && { echo "already there"; exit 0; }
W="$(mktemp -d)"; trap 'rm -rf "$W"' EXIT
git clone -q --depth 1 -b "$VERSION" https://github.com/zhanghai/libarchive-android "$W/a"
git -C "$W/a" submodule -q update --init --depth 1 library/src/main/jni/external/libarchive
J="$W/a/library/src/main/jni"; L="$J/external/libarchive"
(cd "$L/libarchive" && patch -s -p0 < "$J/libarchive.patch")
cmake -S "$L" -B "$W/b" -DCMAKE_BUILD_TYPE=Release -DCMAKE_POSITION_INDEPENDENT_CODE=ON -DBUILD_SHARED_LIBS=OFF -DENABLE_TEST=OFF \
  -DENABLE_TAR=OFF -DENABLE_CPIO=OFF -DENABLE_CAT=OFF -DENABLE_UNZIP=OFF -DENABLE_ACL=OFF -DENABLE_XATTR=OFF -DENABLE_LIBXML2=OFF \
  -DENABLE_EXPAT=OFF -DENABLE_LIBB2=OFF -DENABLE_WERROR=OFF > "$W/cmake.log" || { tail -40 "$W/cmake.log"; exit 1; }
cmake --build "$W/b" --target archive_static -j"$(nproc)" > "$W/make.log" 2>&1 || { tail -40 "$W/make.log"; exit 1; }
mkdir -p "$W/i/android" "$OUT"
cat > "$W/i/android/log.h" <<'H'
#pragma once
#include <stdio.h>
#define ANDROID_LOG_VERBOSE 2
#define ANDROID_LOG_DEBUG 3
#define ANDROID_LOG_INFO 4
#define ANDROID_LOG_WARN 5
#define ANDROID_LOG_ERROR 6
#define __android_log_print(p, t, ...) fprintf(stderr, __VA_ARGS__)
H
JH="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}"
LIBS=""; for l in z bz2 lzma zstd lz4 crypto; do echo 'int main(){return 0;}' | gcc -x c - -o /dev/null -l$l 2>/dev/null && LIBS="$LIBS -l$l"; done
gcc -shared -fPIC -O2 -w -D_GNU_SOURCE -I"$W/i" -I"$JH/include" -I"$JH/include/linux" -I"$L/libarchive" "$J/archive-jni.c" \
  -o "$OUT/libarchive-jni.so" "$W/b/libarchive/libarchive.a" $LIBS
echo "built with$LIBS"
