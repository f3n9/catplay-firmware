# Yocto layer for CatPlay (Carplay2Air)
  
Yocto version: scarthgap  
Depdendencies:  
- meta-clang@scarthgap
- meta-openembedded@scarthgap
- openembedded-core@scarthgap
- bitbake@yocto-5.0.10

## Flashing tools

Run the flasher scripts with `pipx run wizard.py` (or `uv run wizard.py`). Dependencies are installed automatically. See `docs/` for device guides.

## Mini Ultra 3 / Volvo Lyra V2.5

The [Mini Ultra 3 workflow](.github/workflows/build-mini-ultra-3.yml) targets **`ak3918av130-aic8800d80`** only. Its cumulative patch requires CatPlay `e1cf6b04bc2ffba7033274e017ecca68106352ae`. Use `verify_only` to check the patch and run tests without building firmware.

Extract the GitHub artifact ZIP first. From the directory containing `SHA256SUMS`, run `sha256sum -c SHA256SUMS` (macOS: `shasum -a 256 -c SHA256SUMS`). The three entries cover `ak3918av130-aic8800d80.7z`, `ak3918av130-aic8800d80.c2aota.gz` and `version`, **not** the ZIP or decompressed OTA.

Compare the verified `version` with `cat /etc/catplay/version` on the device. It records `VERSION`, `FIRMWARE_GIT_SHA`, `CATPLAY_BASE_SHA`, `BUILD_UTC`, `MACHINE` and `CATPLAY_C2A_SHA256` as one `KEY=value` per line. Compare `sha256sum /usr/bin/catplay_c2a` with `CATPLAY_C2A_SHA256` in the downloaded file. The service restores the runtime copy from `/usr/share/catplay/version` at start. Checksums detect mismatches; they do not authenticate the download.

The 5/14/26-second reconnect watchdog only refreshes local discovery and invitations. At 14 seconds it rebuilds Bonjour and reports the result of a read-only `hostapd_cli ping`. It never selects or disconnects Wi-Fi clients.

While waiting for the USB role switch, CatPlay rechecks the driver once a second without forcing a replug. It acknowledges each valid iAP1 `SetAvailableCurrent` without changing power settings. `USB iAP1 SetAvailableCurrent ACK queued` is logged once per session and confirms only that the reply was queued, not that Lyra received it or requested a role switch.

Bluetooth Wi-Fi handoff uses the V2.3 message list. Wireless sessions still negotiate `iAPChannel` when the phone offers it and a local bridge is present. If the same phone twice reaches `RECORD`, gets a local RTSP 400 and tears down with only the cluster screen open, the next connection omits `iAPChannel` but keeps the negotiated display features. That attempt runs without tunneled media metadata, call state or GPS. A fresh connection can negotiate the tunnel again.

Artwork reception is limited to four concurrent transfers and 2 MiB in total per link. Transfers expire after 15 seconds without data progress. Stopping artwork updates cancels transfers and releases the JPEG. When the car requests artwork again, the bridge asks the phone for a fresh snapshot of the current track. Title or artist corrections with the same nonzero track ID preserve the other metadata and artwork.
