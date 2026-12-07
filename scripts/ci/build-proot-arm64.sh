#!/usr/bin/env bash
set -euo pipefail

# Compiles Termux's Android-patched PRoot and its unbundled ARM64 loader
# using the Android NDK, statically linked against libtalloc.a so no external
# versioned .so libraries are needed on Android 10+.
#
# Outputs:
#   app/src/main/jniLibs/arm64-v8a/libproot.so
#   app/src/main/jniLibs/arm64-v8a/libproot_loader.so

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
OUT_DIR="${REPO_ROOT}/app/src/main/jniLibs/arm64-v8a"
WORK_DIR="${RUNNER_TEMP:-/tmp}/aura-proot-build"
API_LEVEL="${ANDROID_API_LEVEL:-24}"
TALLOC_VERSION="${TALLOC_VERSION:-2.4.2}"
PROOT_REPO="${PROOT_REPO:-https://github.com/termux/proot.git}"

find_ndk() {
  if [[ -n "${ANDROID_NDK_HOME:-}" && -d "${ANDROID_NDK_HOME}" ]]; then
    echo "${ANDROID_NDK_HOME}"
    return
  fi
  if [[ -n "${ANDROID_NDK_ROOT:-}" && -d "${ANDROID_NDK_ROOT}" ]]; then
    echo "${ANDROID_NDK_ROOT}"
    return
  fi
  local sdk_dir="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
  if [[ -n "${sdk_dir}" && -d "${sdk_dir}/ndk" ]]; then
    local latest
    latest="$(find "${sdk_dir}/ndk" -maxdepth 1 -mindepth 1 -type d | sort -V | tail -n 1)"
    if [[ -n "${latest}" ]]; then
      echo "${latest}"
      return
    fi
  fi
  echo "Android NDK not found. Set ANDROID_NDK_HOME or install NDK via sdkmanager." >&2
  exit 1
}

NDK_DIR="$(find_ndk)"
TOOLCHAIN="${NDK_DIR}/toolchains/llvm/prebuilt/linux-x86_64"
if [[ ! -d "${TOOLCHAIN}" ]]; then
  echo "NDK LLVM toolchain not found at ${TOOLCHAIN}" >&2
  exit 1
fi

CC="${TOOLCHAIN}/bin/aarch64-linux-android${API_LEVEL}-clang"
AR="${TOOLCHAIN}/bin/llvm-ar"
STRIP="${TOOLCHAIN}/bin/llvm-strip"
OBJCOPY="${TOOLCHAIN}/bin/llvm-objcopy"
OBJDUMP="${TOOLCHAIN}/bin/llvm-objdump"
READELF="${TOOLCHAIN}/bin/llvm-readelf"

for bin in "$CC" "$AR" "$STRIP" "$OBJCOPY" "$OBJDUMP" "$READELF"; do
  if [[ ! -x "$bin" ]]; then
    echo "Missing required NDK tool: $bin" >&2
    exit 1
  fi
done

rm -rf "${WORK_DIR}"
mkdir -p "${WORK_DIR}/install/include" "${WORK_DIR}/install/lib" "${OUT_DIR}"

echo "==> Building static libtalloc (${TALLOC_VERSION}) for arm64-v8a (API ${API_LEVEL})"
TALLOC_TAR="${WORK_DIR}/talloc-${TALLOC_VERSION}.tar.gz"
curl -fsSL "https://www.samba.org/ftp/talloc/talloc-${TALLOC_VERSION}.tar.gz" -o "${TALLOC_TAR}"
tar -xzf "${TALLOC_TAR}" -C "${WORK_DIR}"
TALLOC_SRC="${WORK_DIR}/talloc-${TALLOC_VERSION}"

IFS='.' read -r TALLOC_MAJOR TALLOC_MINOR TALLOC_RELEASE <<< "${TALLOC_VERSION}"

# Minimal Android Bionic replace.h shim so talloc.c compiles cleanly with clang
# without relying on Samba's Python waf build system.
cat > "${TALLOC_SRC}/replace.h" <<'EOF'
#ifndef AURA_TALLOC_REPLACE_H
#define AURA_TALLOC_REPLACE_H

#define _GNU_SOURCE
#include <errno.h>
#include <fcntl.h>
#include <limits.h>
#include <stdarg.h>
#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/auxv.h>
#include <sys/stat.h>
#include <sys/types.h>
#include <unistd.h>

#define HAVE_BOOL 1
#define HAVE_STDBOOL_H 1
#define HAVE_UINTPTR_T 1
#define HAVE_STRNLEN 1
#define HAVE_DECL_STRNLEN 1
#define HAVE_STRDUP 1
#define HAVE_VASPRINTF 1
#define HAVE_STRLCPY 1
#define HAVE_STRLCAT 1
#define HAVE_SNPRINTF 1
#define HAVE_VSNPRINTF 1
#define HAVE_C99_VSNPRINTF 1
#define HAVE_SYS_AUXV_H 1
#define HAVE_GETAUXVAL 1
#define HAVE_CONSTRUCTOR_ATTRIBUTE 1
#define HAVE_DESTRUCTOR_ATTRIBUTE 1
#define HAVE_VISIBILITY_ATTR 1
#define HAVE_VA_COPY 1

#ifndef MIN
#define MIN(a, b) ((a) < (b) ? (a) : (b))
#endif
#ifndef MAX
#define MAX(a, b) ((a) > (b) ? (a) : (b))
#endif
#ifndef likely
#define likely(x) __builtin_expect(!!(x), 1)
#endif
#ifndef unlikely
#define unlikely(x) __builtin_expect(!!(x), 0)
#endif
#ifndef LIKELY
#define LIKELY(x) likely(x)
#endif
#ifndef UNLIKELY
#define UNLIKELY(x) unlikely(x)
#endif
#ifndef _PUBLIC_
#define _PUBLIC_ __attribute__((visibility("default")))
#endif
#ifndef PUBLIC
#define PUBLIC _PUBLIC_
#endif
#ifndef PRIVATE
#define PRIVATE static
#endif
#ifndef PRINTF_ATTRIBUTE
#define PRINTF_ATTRIBUTE(a1, a2) __attribute__((format(__printf__, a1, a2)))
#endif
#ifndef NONNULL
#define NONNULL(param) param
#endif
#ifndef FALL_THROUGH
#define FALL_THROUGH __attribute__((fallthrough))
#endif
#ifndef discard_const
#define discard_const(ptr) ((void *)((uintptr_t)(ptr)))
#endif
#ifndef discard_const_p
#define discard_const_p(type, ptr) ((type *)(uintptr_t)(const void *)(ptr))
#endif
#ifndef ZERO_STRUCT
#define ZERO_STRUCT(x) memset((char *)&(x), 0, sizeof(x))
#endif
#ifndef ZERO_STRUCTP
#define ZERO_STRUCTP(x) do { if ((x) != NULL) memset((char *)(x), 0, sizeof(*(x))); } while (0)
#endif

#endif
EOF

"$CC" -O2 -fPIC -Wall \
  -DTALLOC_BUILD_VERSION_MAJOR="${TALLOC_MAJOR}" \
  -DTALLOC_BUILD_VERSION_MINOR="${TALLOC_MINOR}" \
  -DTALLOC_BUILD_VERSION_RELEASE="${TALLOC_RELEASE}" \
  -I"${TALLOC_SRC}" \
  -c "${TALLOC_SRC}/talloc.c" \
  -o "${WORK_DIR}/talloc.o"
"$AR" rcs "${WORK_DIR}/install/lib/libtalloc.a" "${WORK_DIR}/talloc.o"
cp "${TALLOC_SRC}/talloc.h" "${WORK_DIR}/install/include/talloc.h"

echo "==> Cloning and compiling Termux PRoot (unbundled loader for Android 10+ W^X)"
PROOT_SRC="${WORK_DIR}/proot"
git clone --depth 1 "${PROOT_REPO}" "${PROOT_SRC}"

# Modern NDK Clang (r27–r30) rejects implicit declarations of strcmp/memset in ashmem_memfd.c
ASHMEM_C="${PROOT_SRC}/src/extension/ashmem_memfd/ashmem_memfd.c"
if [[ -f "${ASHMEM_C}" ]] && ! grep -q '#include <string.h>' "${ASHMEM_C}"; then
  sed -i '1i #include <string.h>' "${ASHMEM_C}"
fi

make -C "${PROOT_SRC}/src" clean || true
env \
  CC="${CC}" \
  STRIP="${STRIP}" \
  OBJCOPY="${OBJCOPY}" \
  OBJDUMP="${OBJDUMP}" \
  PROOT_UNBUNDLE_LOADER="/data/local/tmp" \
  CPPFLAGS="-I${WORK_DIR}/install/include -D_FILE_OFFSET_BITS=64 -D_GNU_SOURCE -D__ANDROID__" \
  CFLAGS="-O2 -fPIE" \
  LDFLAGS="-L${WORK_DIR}/install/lib -pie -Wl,-Bstatic -ltalloc -Wl,-Bdynamic" \
  make -C "${PROOT_SRC}/src" -j"$(nproc)" V=1 proot loader/loader

PROOT_BIN="${PROOT_SRC}/src/proot"
LOADER_BIN="${PROOT_SRC}/src/loader/loader"

if [[ ! -f "${PROOT_BIN}" || ! -f "${LOADER_BIN}" ]]; then
  echo "Expected PRoot binaries were not generated." >&2
  exit 1
fi

cp "${PROOT_BIN}" "${OUT_DIR}/libproot.so"
cp "${LOADER_BIN}" "${OUT_DIR}/libproot_loader.so"
"${STRIP}" --strip-unneeded "${OUT_DIR}/libproot.so" || true
"${STRIP}" --strip-unneeded "${OUT_DIR}/libproot_loader.so" || true
chmod 0755 "${OUT_DIR}/libproot.so" "${OUT_DIR}/libproot_loader.so"

echo "==> Verifying generated ARM64 ELF binaries"
for target in "${OUT_DIR}/libproot.so" "${OUT_DIR}/libproot_loader.so"; do
  file "$target"
  if ! "${READELF}" -h "$target" | grep -q "AArch64"; then
    echo "Binary is not AArch64 ELF: $target" >&2
    exit 1
  fi
  echo "Dynamic dependencies for $(basename "$target"):"
  "${READELF}" -d "$target" | grep NEEDED || echo "  (none — static/standalone)"
done

sha256sum "${OUT_DIR}/libproot.so" "${OUT_DIR}/libproot_loader.so"
echo "==> PRoot ARM64 build complete."
