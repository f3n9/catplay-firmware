FILESEXTRAPATHS:prepend := "${THISDIR}/${PN}:"
BUSYBOX_SPLIT_SUID = "0"

SRC_URI += "file://busybox-more.cfg file://inittab"
SRC_URI:append:ak3918av130-aic8800d80 = " file://catplay-sha256.cfg"

