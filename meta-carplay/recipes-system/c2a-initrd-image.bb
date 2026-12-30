DESCRIPTION = "Minimal CarPlay system"
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COREBASE}/meta/files/common-licenses/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

inherit c2a-image-initrd

# On Mini Ultra the FIT's EROFS (not the writable system image) is mounted at /.
# Stamp after all rootfs post-processing, including stripping and optional UPX.
# image.bbclass tracks this hook's getVar calls and appends unordered IMAGE_TYPEDEP
# names to do_image[vardeps] without a leading space. Leave that flag to OE.
IMAGE_PREPROCESS_COMMAND:prepend = "${@'catplay_stamp_release ' if d.getVar('CATPLAY_RELEASE') and d.getVar('MACHINE') == 'ak3918av130-aic8800d80' else ''}"

python catplay_stamp_release() {
    import hashlib
    import re
    from pathlib import Path

    root = Path(d.getVar("IMAGE_ROOTFS"))
    binary = root / "usr/bin/catplay_c2a"
    if not binary.is_file() or not binary.stat().st_size:
        bb.fatal("Missing or empty catplay_c2a in the runtime image")
    if not any(p.is_symlink() or p.is_file() for p in (root / "usr/bin/sha256sum", root / "bin/sha256sum")):
        bb.fatal("Missing sha256sum in the runtime image")
    fields = {
        "VERSION": d.getVar("CATPLAY_RELEASE"),
        "FIRMWARE_GIT_SHA": d.getVar("CATPLAY_FIRMWARE_SHA"),
        "CATPLAY_BASE_SHA": d.getVar("CATPLAY_BASE_SHA"),
        "BUILD_UTC": d.getVar("CATPLAY_BUILD_UTC"),
        "MACHINE": d.getVar("MACHINE"),
        "CATPLAY_C2A_SHA256": hashlib.sha256(binary.read_bytes()).hexdigest(),
    }
    for key in ("FIRMWARE_GIT_SHA", "CATPLAY_BASE_SHA"):
        if not re.fullmatch("[0-9a-f]{40}", fields[key] or ""):
            bb.fatal("Invalid release field: " + key)
    if not re.fullmatch("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}Z", fields["BUILD_UTC"] or ""):
        bb.fatal("Invalid release build time")
    content = "".join(f"{key}={value}\n" for key, value in fields.items())
    for path in (root / "usr/share/catplay/version", root / "etc/catplay/version",
                 Path(d.getVar("IMGDEPLOYDIR")) / "catplay-version"):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="ascii")
        path.chmod(0o644)
}
