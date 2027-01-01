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

The [Mini Ultra 3 workflow](.github/workflows/build-mini-ultra-3.yml) targets **`ak3918av130-aic8800d80`** only. Its cumulative patch requires CatPlay `e1cf6b04bc2ffba7033274e017ecca68106352ae`. Use `verify_only` to check the patch, compile the two USB HID objects against host headers and run tests without building firmware.

Extract the GitHub artifact ZIP first. From the directory containing `SHA256SUMS`, run `sha256sum -c SHA256SUMS` (macOS: `shasum -a 256 -c SHA256SUMS`). The three entries cover `ak3918av130-aic8800d80.7z`, `ak3918av130-aic8800d80.c2aota.gz` and `version`, **not** the ZIP or decompressed OTA.

Compare the verified `version` with `cat /etc/catplay/version` on the device. It records `VERSION`, `FIRMWARE_GIT_SHA`, `CATPLAY_BASE_SHA`, `BUILD_UTC`, `MACHINE` and `CATPLAY_C2A_SHA256` as one `KEY=value` per line. Compare `sha256sum /usr/bin/catplay_c2a` with `CATPLAY_C2A_SHA256` in the downloaded file. The service restores the runtime copy from `/usr/share/catplay/version` at start. Checksums detect mismatches; they do not authenticate the download.

The 5/14/26-second reconnect watchdog only refreshes local discovery and invitations. At 14 seconds it rebuilds Bonjour and reports the result of a read-only `hostapd_cli ping`. It never selects or disconnects Wi-Fi clients. Bluetooth paging tracks the current task, so a cancelled task cannot mark its replacement idle. A receiver invitation with a target MAC waits for that exact Bonjour device, not the first Sensus or Lyra name. Unresolved invitations expire after 14 seconds. Untargeted and legacy discovery require a single unmasked candidate.

While waiting for the USB role switch, CatPlay rechecks the driver once a second and allows 120 seconds for slow starts. Only a fresh `enabled` reading can trigger the one startup replug at that timeout, not a cached state, suspension or a driver recovery. It acknowledges `SetAvailableCurrent` without changing power settings. `ACK queued`, `ACK accepted by driver` and the kernel's `ACK HID completion: status=0` distinguish queueing, character-device write and completed USB transfer. None proves Lyra processed the reply. Only the host can request the role switch (`0x51`).

The kernel can bind `g_iphone` and buffer HID input before CatPlay opens the pipe. A second `performing device bind` reuses that instance; a soft replug actually unregisters the gadget and registers it again after 1.5 seconds. Check `HID report descriptor completion` (standard `0x2200`, not the earlier probe), then `HID first OUT fragment queued for userspace`. The role-switch wait logs include `(reads,decoded,tx queued)` for the current pipe. `(0,0,0)` means no input reached that pipe. Nonzero reads with zero decoded frames indicate incomplete or unrecognized input. The phone role waits for the host's DETECT or legacy traffic; it can still report `Detecting` after replying to DETECT while waiting for SYN.

For an optional cold-start comparison, leave Lyra at the same size and compare the default with `g_iphone_start_delay=5` in `/persist/config.txt`, restoring the previous setting afterwards. This delays **both** the module and CatPlay, not just the pipe. Compare the interval from `enabled` to the first HID OUT and `0x51`, using kernel timestamps only. This tests enumeration timing, not a known Lyra workaround.

`GetiPodPreferences` (`0/41`, hex `0x00/0x29`) gets a class-specific reply (`0x2a`) or a negative ACK. Legacy video screen configuration (`01`) and monitor aspect ratio (`0a`) are not CarPlay display settings. `RequestExtendedInterfaceMode` (`0/3`) gets `ReturnExtendedInterfaceMode` (`0/4`) with the current legacy UI mode and the original transaction ID, if any. Compare `ReturnExtendedInterfaceMode queued` with the kernel's `ReturnExtendedInterfaceMode HID completion` and the first host `0x51`. The first six unhandled and first six undecodable commands per link are logged by number only.

At 10, 30 and 60 seconds, `USB waiting for RoleSwitch` distinguishes the last received command from locally pending transactions. `(10, 2)` is the local `GetAccessorySampleRateCaps` query. CatPlay skips it if the accessory omits digital audio from its declared lingoes or already supplied rates in a valid FID token. Repeated certificate sections do not reserve additional IDs. Check `EndIDPS`, query queueing, HID completion and the matching response or rejection separately. A mode or preference query with the same numeric ID never completes the audio request.

Once the driver reports a role switch or a new bulk accessory, CatPlay retires the old HID pipe before processing stale I/O errors. A failed probe is left to the driver's rebind. After 15 seconds of unstable multicast, CatPlay retries USB NCM configuration or rechecks the local wireless interface once. Stalled USB role switch and multicast share one startup soft-replug attempt before switching to passive checks.

An iPhone disconnect cancels its outstanding commands and clears its mode changes without ending a healthy wired session. Main and cluster reverse TCP streams can be set up again independently after timeout or EOF. An active stream still rejects duplicate `SETUP`. After `RECORD` and a main display request, CatPlay waits for a nonempty phone keyframe accepted by the car transmit queue. This is not confirmation that Lyra displayed it. If the screen is available, it requests a keyframe at 8 seconds and retries the main UI once at 18 seconds. Calls, speech and mode changes suspend the timer; cluster-only use does not start it.

Wireless sessions negotiate `iAPChannel` when the phone offers it and the local bridge is available. The receiver reassembles inbound iAP2 frames from encrypted type 130 `DataStream` packages and sends replies over the RTSP event channel. `phone link writable` is not identification or authentication. Look for both `IdentificationAccepted` and `AuthenticationSucceeded` in either order. Only then are media and call subscriptions started, once. A missing result leaves these subscriptions pending; there is no authentication timeout bypass. Vehicle GPS is neither advertised nor forwarded by default; phone positioning is unchanged.

`Now Playing subscription queued` means local iAP2 enqueue. For the first two `0x5000` transfers, `iAPSendMessage submitted` indicates RTSP submission, `tcp_written=true` confirms the socket accepted the buffered batch, and `RTSP=200` is the FIFO event response, not confirmation of an active subscription. `unconfirmed` does not prove a write failed. Check `phone bridge ready`, `first 0x5001 decoded`, `first phone update` (field presence only), `car subscribed` and `first car update queued=true`. The car may subscribe first. Queueing does not confirm display on Lyra or the cluster.

The initial request includes artwork but not the playback queue. If a non-duplex main media stream opens at least 10 seconds after bridge readiness with no usable update, the car wants artwork and title or artist, and the phone is writable with no active calls, CatPlay can request metadata without artwork once per phone session. This sends no stop command, has no timer loop, and does not disable artwork reception. A fresh artwork subscription after a stop or a new phone session requests artwork again.

The AirPlay identity includes exactly one wireless CarPlay transport (field 24, `wireless_components=1`), matching the Bluetooth handoff even though the tunnel has no SSID. It does not offer Bluetooth, USB, Wi-Fi provisioning, unused outgoing dialing, phone lists or device UUID updates. A transport rejection is terminal for this auxiliary channel; only rejected optional control, call or device-name message IDs allow one reduced offer before acceptance. `IdentificationRejected` reports field names and matching message IDs, not field values. A terminal `Stopping failed wireless iAPChannel` reports the stage, error category and last registered incoming control message ID. The auxiliary channel can fail without ending RTSP, video or audio.

For a failed stream `SETUP`, rate-limited diagnostics report the stream type and field structure, not the plist or UUID. A `400 (plist)` and byte count alone do not identify the stream. A one-connection fallback without `iAPChannel` requires two matching failures on the same phone: a tunnel error after `RECORD`, or a matching data-like or unreadable binary `SETUP` before the cluster opens. Each attempt must open only the cluster display and end in session `TEARDOWN` within 10 seconds of `RECORD`, even if that socket already closed. Multiple errors in one attempt count once. A valid iAP2 frame, main screen setup, different phone or 60 seconds without a retry breaks the streak. Other RTSP errors do not count. Normal negotiation resumes after the fallback.

Artwork reception is limited to four concurrent transfers and 2 MiB in total per link. Transfers expire after 15 seconds without data progress. For the current track and subscription, a failed reception can request one fresh snapshot and a failed send can retry once after one second. Changing tracks, unsubscribing or disconnecting invalidates pending retries. Title or artist corrections with the same nonzero track ID preserve the other metadata and artwork.

Call state is tracked by UUID. Resubscribing replays active calls, including held calls. A phone disconnect sends disconnected state to the car, not a hang-up command to the phone.
