# Notes for working on this repo

Android app (plain Java, no Gradle, no AndroidX) that switches audio between HDMI and optical on a rooted Ugoos SK1 (Amlogic S928X, Android 14). See README for behaviour.

## Building in a fresh environment
- SDK pieces can be fetched from dl.google.com/android/repository:
  `build-tools_r35_linux.zip` (unzips to `android-15/`) and `platform-34-ext7_r03.zip` (unzips to `android-34/`).
- `BUILD_TOOLS=<android-15 dir> ANDROID_JAR=<android-34>/android.jar KEYSTORE=... KEYSTORE_PASS=... ./build.sh`
- Must use build-tools 35+. d8 from 34 crashes (NPE) on JDK 21 class files because of MethodParameters entries with no name.
- javac uses `--release 8`. Don't switch to `-bootclasspath android.jar`: that breaks lambdas.
- Bump `versionCode` / `versionName` in AndroidManifest.xml for each release. build.sh reads them from there.

## Signing
- The keystore is never committed. Updates must be signed with the owner's existing key (alias `router`) or they won't install over the current copy. Ask the owner for it when a release build is needed.

## Hardware facts verified on the owner's SK1
- Mixer controls: `Audio hdmi-out mute`, `Audio spdif mute` (optical), `Audio spdif format`, `HDMITX Audio Source Select` (Spdif / Spdif_b).
- E-AC3: HDMI is fed from spdif_b (bitstream), and optical gets a stereo PCM downmix.
- AC3: HDMI and optical share spdif A (bitstream) unless `encoded_surround_output=1` (None), in which case it's stereo PCM. Apps only check this when playback starts.
- `Audio spdif mute 1` silences optical without affecting HDMI. Owner confirmed it on E-AC3 and in general use with v1.1.
- The HDMI mute holds through seeking, new titles and app restarts.
- Regular toasts don't show on this firmware, so the notice uses TYPE_ACCESSIBILITY_OVERLAY.

## Settings (SharedPreferences "router")
`app:<pkg>` / `night:<pkg>` = H (optical) / S (HDMI) / B (both); `defaultMode`, `nightDefault`; `nightOn`, `nightStart`, `nightEnd` (minutes); `hdmiName`, `hdmiIcon`, `optName`, `optIcon`, `forceStereo`; `speakerSurround` (saved normal surround value). Keep these keys backward compatible.

## Open work: optical lip-sync offset
The owner's headphones (on optical) lag the picture slightly in Jellyfin. YouTube seemed fine. The fix has to make apps hold back the video (report extra output latency), not delay the audio. Candidates: Android's additional output device delay (needs HAL support), or an Amlogic HAL parameter/property. Ask for the Diagnostics report (v1.3+) and look at the "delay/latency strings" and properties sections to find what the HAL supports before building anything.
