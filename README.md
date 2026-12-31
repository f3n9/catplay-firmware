# Yocto layer for CatPlay (Carplay2Air)
  
Yocto version: scarthgap  
Depdendencies:  
- meta-clang@scarthgap
- meta-openembedded@scarthgap
- openembedded-core@scarthgap
- bitbake@yocto-5.0.10

## Flashing tools

Run the flasher scripts with `pipx run wizard.py` (or `uv run wizard.py`). Dependencies are installed automatically. See `docs/` for device guides.

## Mini Ultra 3 / Volvo Lyra V2.6

The [Mini Ultra 3 workflow](.github/workflows/build-mini-ultra-3.yml) targets **`ak3918av130-aic8800d80`** only. Its cumulative patch requires CatPlay `e1cf6b04bc2ffba7033274e017ecca68106352ae`. Use `verify_only` to check the patch and run tests without building firmware.

Extract the GitHub artifact ZIP first. From the directory containing `SHA256SUMS`, run `sha256sum -c SHA256SUMS` (macOS: `shasum -a 256 -c SHA256SUMS`). The three entries cover `ak3918av130-aic8800d80.7z`, `ak3918av130-aic8800d80.c2aota.gz` and `version`, **not** the ZIP or decompressed OTA.

Compare the verified `version` with `cat /etc/catplay/version` on the device. It records `VERSION`, `FIRMWARE_GIT_SHA`, `CATPLAY_BASE_SHA`, `BUILD_UTC`, `MACHINE` and `CATPLAY_C2A_SHA256` as one `KEY=value` per line. Compare `sha256sum /usr/bin/catplay_c2a` with `CATPLAY_C2A_SHA256` in the downloaded file. The service restores the runtime copy from `/usr/share/catplay/version` at start. Checksums detect mismatches; they do not authenticate the download.

The 5/14/26-second reconnect watchdog only refreshes local discovery and invitations. At 14 seconds it rebuilds Bonjour and reports the result of a read-only `hostapd_cli ping`. It never selects or disconnects Wi-Fi clients. Bluetooth paging tracks the current task, so a cancelled task cannot mark its replacement idle. A receiver invitation with a target MAC waits for that exact Bonjour device, not the first Sensus or Lyra name. Unresolved invitations expire after 14 seconds. Untargeted and legacy discovery require a single unmasked candidate.

While waiting for the USB role switch, CatPlay rechecks the driver once a second and allows 120 seconds for slow starts. It acknowledges each valid iAP1 `SetAvailableCurrent` without changing power settings. `USB iAP1 SetAvailableCurrent ACK queued` confirms only that the reply was queued, not that Lyra received it or requested a role switch. After 15 seconds of unstable multicast, CatPlay retries USB NCM configuration or rechecks the local wireless interface once. Stalled USB role switch and multicast share one startup soft-replug attempt before switching to passive checks.

An iPhone disconnect cancels its outstanding commands and clears its mode changes without ending a healthy wired session. Main and cluster reverse TCP streams can be set up again independently after timeout or EOF. An active stream still rejects duplicate `SETUP`. After `RECORD` and a main display request, CatPlay waits for a nonempty phone keyframe accepted by the car transmit queue. This is not confirmation that Lyra displayed it. If the screen is available, it requests a keyframe at 8 seconds and retries the main UI once at 18 seconds. Calls, speech and mode changes suspend the timer; cluster-only use does not start it.

Wireless sessions negotiate `iAPChannel` when the phone offers it and the local bridge is available. A failed tunnel can lose media and call synchronization without ending RTSP, video or audio. Only two consecutive cluster-only session teardowns by the same phone after a post-`RECORD` tunnel failure suppress the tunnel for one connection. An unrelated RTSP 400 does not count. Vehicle GPS is neither advertised nor forwarded by default; phone positioning is unchanged.

Artwork reception is limited to four concurrent transfers and 2 MiB in total per link. Transfers expire after 15 seconds without data progress. For the current track and subscription, a failed reception can request one fresh snapshot and a failed send can retry once after one second. Changing tracks, unsubscribing or disconnecting invalidates pending retries. Title or artist corrections with the same nonzero track ID preserve the other metadata and artwork.

Call state is tracked by UUID. Resubscribing replays active calls, including held calls. A phone disconnect sends disconnected state to the car, not a hang-up command to the phone.
