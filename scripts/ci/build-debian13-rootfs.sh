#!/usr/bin/env bash
set -euo pipefail

# Builds a real Debian 13 (trixie) ARM64 root filesystem with XFCE4, X11,
# TigerVNC, and noVNC/websockify, and packages it into:
#   app/src/main/assets/linux/debian13-arm64.tar.zst
#   app/src/main/assets/linux/manifest.json
#
# Profiles (ROOTFS_PROFILE):
#   minimal  - Debian 13 + XFCE4 + Thunar + XFCE Terminal + Mousepad + Galculator + TigerVNC/noVNC
#   standard - minimal + Firefox ESR
#   full     - standard + LibreOffice Writer/Calc + GIMP
#
# Requires root/sudo privileges on an x86_64 or arm64 Linux CI runner with:
#   debootstrap, qemu-user-static, zstd, tar, python3, debian-archive-keyring

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
OUT_DIR="${REPO_ROOT}/app/src/main/assets/linux"
WORK_DIR="${RUNNER_TEMP:-/tmp}/aura-debian13-rootfs"
ROOTFS_DIR="${WORK_DIR}/rootfs"
PROFILE="${ROOTFS_PROFILE:-standard}"
DEBIAN_SUITE="${DEBIAN_SUITE:-trixie}"
DEBIAN_MIRROR="${DEBIAN_MIRROR:-http://deb.debian.org/debian}"
ZSTD_LEVEL="${ZSTD_LEVEL:-15}"

if [[ "${EUID}" -ne 0 ]]; then
  echo "This script must run with root privileges (sudo) for debootstrap and chroot." >&2
  exit 1
fi

case "${PROFILE}" in
  minimal|standard|full) ;;
  *)
    echo "Unsupported ROOTFS_PROFILE='${PROFILE}'. Expected minimal, standard, or full." >&2
    exit 1
    ;;
esac

cleanup() {
  set +e
  for mnt in "${ROOTFS_DIR}/dev/pts" "${ROOTFS_DIR}/dev" "${ROOTFS_DIR}/proc" "${ROOTFS_DIR}/sys"; do
    if mountpoint -q "$mnt" 2>/dev/null; then
      umount -lf "$mnt" 2>/dev/null || true
    fi
  done
}
trap cleanup EXIT

rm -rf "${WORK_DIR}"
mkdir -p "${ROOTFS_DIR}" "${OUT_DIR}"

echo "==> Stage 1: Bootstrapping Debian 13 (${DEBIAN_SUITE}) arm64 base"
debootstrap \
  --arch=arm64 \
  --variant=minbase \
  --foreign \
  "${DEBIAN_SUITE}" \
  "${ROOTFS_DIR}" \
  "${DEBIAN_MIRROR}"

QEMU_BIN="$(command -v qemu-aarch64-static || command -v qemu-aarch64 || true)"
if [[ -z "${QEMU_BIN}" ]]; then
  echo "Neither qemu-aarch64-static nor qemu-aarch64 found. Install qemu-user-static or qemu-user-binfmt." >&2
  exit 1
fi
QEMU_NAME="$(basename "${QEMU_BIN}")"
cp "${QEMU_BIN}" "${ROOTFS_DIR}/usr/bin/${QEMU_NAME}"

echo "==> Stage 2: Completing debootstrap second-stage inside arm64 chroot"
chroot "${ROOTFS_DIR}" /debootstrap/debootstrap --second-stage

# Prevent background daemons from launching during chroot package installation
cat > "${ROOTFS_DIR}/usr/sbin/policy-rc.d" <<'EOF'
#!/bin/sh
exit 101
EOF
chmod 0755 "${ROOTFS_DIR}/usr/sbin/policy-rc.d"

cat > "${ROOTFS_DIR}/etc/apt/sources.list" <<EOF
deb ${DEBIAN_MIRROR} ${DEBIAN_SUITE} main contrib non-free-firmware
deb ${DEBIAN_MIRROR} ${DEBIAN_SUITE}-updates main contrib non-free-firmware
deb http://security.debian.org/debian-security ${DEBIAN_SUITE}-security main contrib non-free-firmware
EOF

cat > "${ROOTFS_DIR}/etc/apt/apt.conf.d/99aura-minimal" <<'EOF'
APT::Install-Recommends "false";
APT::Install-Suggests "false";
EOF

echo "aura-desktop" > "${ROOTFS_DIR}/etc/hostname"
cat > "${ROOTFS_DIR}/etc/hosts" <<'EOF'
127.0.0.1 localhost aura-desktop
::1       localhost ip6-localhost ip6-loopback
EOF

mount -t proc /proc "${ROOTFS_DIR}/proc"
mount -t sysfs /sys "${ROOTFS_DIR}/sys"
mount --bind /dev "${ROOTFS_DIR}/dev"
mount --bind /dev/pts "${ROOTFS_DIR}/dev/pts"

BASE_PACKAGES=(
  ca-certificates
  locales
  dbus-x11
  procps
  psmisc
  curl
  bash-completion
  x11-xserver-utils
  x11-utils
  xauth
  xfce4-session
  xfwm4
  xfce4-panel
  xfce4-settings
  xfdesktop4
  thunar
  xfce4-terminal
  mousepad
  galculator
  fonts-dejavu-core
  fonts-noto-core
  adwaita-icon-theme
  tigervnc-standalone-server
  novnc
  python3-websockify
  python3-numpy
)

EXTRA_PACKAGES=()
if [[ "${PROFILE}" == "standard" || "${PROFILE}" == "full" ]]; then
  EXTRA_PACKAGES+=(firefox-esr)
fi
if [[ "${PROFILE}" == "full" ]]; then
  EXTRA_PACKAGES+=(libreoffice-writer libreoffice-calc gimp)
fi

echo "==> Installing XFCE4 + X11 + TigerVNC/noVNC (profile: ${PROFILE})"
chroot "${ROOTFS_DIR}" /usr/bin/env -i \
  HOME=/root \
  TERM=xterm-256color \
  PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
  DEBIAN_FRONTEND=noninteractive \
  bash -c "
    set -euo pipefail
    apt-get update
    apt-get install -y --no-install-recommends ${BASE_PACKAGES[*]} ${EXTRA_PACKAGES[*]}
    sed -i 's/^# *en_US.UTF-8 UTF-8/en_US.UTF-8 UTF-8/' /etc/locale.gen
    locale-gen
    update-locale LANG=en_US.UTF-8
  "

echo "==> Configuring dedicated non-root Linux desktop user (aura)"
chroot "${ROOTFS_DIR}" /usr/bin/env -i \
  PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
  bash -c "
    set -euo pipefail
    if ! id -u aura >/dev/null 2>&1; then
      useradd -m -u 1000 -s /bin/bash aura
    fi
    mkdir -p /home/aura/Desktop /home/aura/Documents /home/aura/Downloads /home/aura/.config/xfce4
    chown -R 1000:1000 /home/aura
  "

echo "==> Installing localhost-only desktop session startup & shutdown scripts"
cat > "${ROOTFS_DIR}/usr/local/bin/aura-start-desktop.sh" <<'EOF'
#!/usr/bin/env bash
set -euo pipefail

# Starts a strictly localhost-only XFCE4 desktop exposed via TigerVNC (:1)
# and noVNC/websockify on 127.0.0.1:6080. Never binds to external interfaces.

export HOME="${HOME:-/home/aura}"
export USER="${USER:-aura}"
export LANG="en_US.UTF-8"
export DISPLAY=":1"
export XDG_RUNTIME_DIR="${XDG_RUNTIME_DIR:-/tmp/aura-runtime}"
mkdir -p "${XDG_RUNTIME_DIR}" "${HOME}/.vnc"
chmod 0700 "${XDG_RUNTIME_DIR}"

RESOLUTION="${AURA_RESOLUTION:-1280x720}"
VNC_PORT="${AURA_VNC_PORT:-5901}"
WS_PORT="${AURA_WS_PORT:-6080}"

cat > "${HOME}/.vnc/xstartup" <<'XEOF'
#!/bin/sh
unset SESSION_MANAGER
unset DBUS_SESSION_BUS_ADDRESS
exec dbus-launch --exit-with-session startxfce4
XEOF
chmod 0755 "${HOME}/.vnc/xstartup"

# Stop any stale session first
/usr/local/bin/aura-stop-desktop.sh >/dev/null 2>&1 || true

# Bind TigerVNC strictly to localhost (127.0.0.1)
Xtigervnc :1 \
  -localhost yes \
  -rfbport "${VNC_PORT}" \
  -geometry "${RESOLUTION}" \
  -depth 24 \
  -SecurityTypes None \
  -AlwaysShared \
  >/tmp/aura-vnc.log 2>&1 &
VNC_PID=$!
echo "${VNC_PID}" > "${XDG_RUNTIME_DIR}/vnc.pid"

sleep 1
DISPLAY=:1 "${HOME}/.vnc/xstartup" >/tmp/aura-xfce.log 2>&1 &
XFCE_PID=$!
echo "${XFCE_PID}" > "${XDG_RUNTIME_DIR}/xfce.pid"

# Bind WebSocket bridge strictly to 127.0.0.1
websockify --web /usr/share/novnc "127.0.0.1:${WS_PORT}" "127.0.0.1:${VNC_PORT}" >/tmp/aura-websockify.log 2>&1 &
WS_PID=$!
echo "${WS_PID}" > "${XDG_RUNTIME_DIR}/websockify.pid"

echo "AURA_DESKTOP_READY http://127.0.0.1:${WS_PORT}/vnc.html?autoconnect=1&resize=remote"
wait "${VNC_PID}"
EOF

cat > "${ROOTFS_DIR}/usr/local/bin/aura-stop-desktop.sh" <<'EOF'
#!/usr/bin/env bash
set -euo pipefail
XDG_RUNTIME_DIR="${XDG_RUNTIME_DIR:-/tmp/aura-runtime}"
for name in websockify xfce vnc; do
  pidfile="${XDG_RUNTIME_DIR}/${name}.pid"
  if [[ -f "${pidfile}" ]]; then
    pid="$(cat "${pidfile}")"
    kill -TERM "${pid}" 2>/dev/null || true
    rm -f "${pidfile}"
  fi
done
EOF

chmod 0755 "${ROOTFS_DIR}/usr/local/bin/aura-start-desktop.sh" "${ROOTFS_DIR}/usr/local/bin/aura-stop-desktop.sh"

echo "==> Querying verified installed Linux applications inside chroot"
INSTALLED_APPS_JSON="$(chroot "${ROOTFS_DIR}" python3 - <<'PYEOF'
import json, os, subprocess

candidates = [
    ("xfce4-terminal", "XFCE Terminal", "/usr/bin/xfce4-terminal", "System"),
    ("thunar", "Thunar File Manager", "/usr/bin/thunar", "Files"),
    ("mousepad", "Mousepad Editor", "/usr/bin/mousepad", "Accessories"),
    ("galculator", "Calculator", "/usr/bin/galculator", "Accessories"),
    ("firefox-esr", "Firefox ESR", "/usr/bin/firefox-esr", "Internet"),
    ("libreoffice-writer", "LibreOffice Writer", "/usr/bin/lowriter", "Office"),
    ("libreoffice-calc", "LibreOffice Calc", "/usr/bin/localc", "Office"),
    ("gimp", "GIMP", "/usr/bin/gimp", "Graphics"),
]

verified = []
for pkg, label, binary, category in candidates:
    if os.path.isfile(binary) and os.access(binary, os.X_OK):
        ver = subprocess.run(
            ["dpkg-query", "-W", "-f=${Version}", pkg],
            capture_output=True, text=True
        ).stdout.strip()
        verified.append({
            "package": pkg,
            "name": label,
            "exec": binary,
            "category": category,
            "version": ver or "unknown"
        })

print(json.dumps(verified, indent=2))
PYEOF
)"

echo "==> Cleaning caches, docs, and temporary build artifacts"
chroot "${ROOTFS_DIR}" /usr/bin/env -i \
  PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
  bash -c "
    set -euo pipefail
    apt-get autoremove -y
    apt-get clean
    rm -rf /var/lib/apt/lists/* /var/cache/apt/archives/*.deb /tmp/* /var/tmp/*
    rm -rf /usr/share/doc/* /usr/share/man/* /usr/share/info/*
  "

cleanup
rm -f "${ROOTFS_DIR}/usr/sbin/policy-rc.d" "${ROOTFS_DIR}/usr/bin/${QEMU_NAME}" "${ROOTFS_DIR}/usr/bin/qemu-aarch64-static" "${ROOTFS_DIR}/usr/bin/qemu-aarch64"

UNCOMPRESSED_BYTES="$(du -sb "${ROOTFS_DIR}" | awk '{print $1}')"
ARCHIVE_PATH="${OUT_DIR}/debian13-arm64.tar.zst"
MANIFEST_PATH="${OUT_DIR}/manifest.json"

echo "==> Packing rootfs to ${ARCHIVE_PATH} (zstd -${ZSTD_LEVEL})"
tar --numeric-owner --xattrs -C "${ROOTFS_DIR}" -cf - . | zstd -T0 -"${ZSTD_LEVEL}" -f -o "${ARCHIVE_PATH}"

echo "==> Verifying archive integrity and path-traversal safety"
zstd -t "${ARCHIVE_PATH}"
if zstd -dc "${ARCHIVE_PATH}" | tar -tf - | grep -Eq '(^/|^\.\./|/\.\./|/\.\.$)'; then
  echo "Unsafe path traversal entry detected in archive!" >&2
  exit 1
fi

ARCHIVE_SHA256="$(sha256sum "${ARCHIVE_PATH}" | awk '{print $1}')"
COMPRESSED_BYTES="$(stat -c%s "${ARCHIVE_PATH}")"

export DEBIAN_SUITE PROFILE ARCHIVE_SHA256 COMPRESSED_BYTES UNCOMPRESSED_BYTES INSTALLED_APPS_JSON MANIFEST_PATH
python3 - <<'PYEOF'
import json, os, datetime

manifest = {
    "schemaVersion": 1,
    "distro": f"Debian 13 ({os.environ['DEBIAN_SUITE']})",
    "arch": "arm64-v8a",
    "profile": os.environ["PROFILE"],
    "archive": "debian13-arm64.tar.zst",
    "sha256": os.environ["ARCHIVE_SHA256"],
    "compressedBytes": int(os.environ["COMPRESSED_BYTES"]),
    "uncompressedBytes": int(os.environ["UNCOMPRESSED_BYTES"]),
    "defaultUser": "aura",
    "desktop": "XFCE 4",
    "displayTransport": "localhost-tigervnc-novnc",
    "startScript": "/usr/local/bin/aura-start-desktop.sh",
    "stopScript": "/usr/local/bin/aura-stop-desktop.sh",
    "builtAtUtc": datetime.datetime.now(datetime.timezone.utc).isoformat(),
    "installedApps": json.loads(os.environ["INSTALLED_APPS_JSON"]),
}

with open(os.environ["MANIFEST_PATH"], "w", encoding="utf-8") as f:
    json.dump(manifest, f, indent=2)
    f.write("\n")
PYEOF

echo "==> Rootfs build complete:"
ls -lh "${ARCHIVE_PATH}" "${MANIFEST_PATH}"
cat "${MANIFEST_PATH}"
