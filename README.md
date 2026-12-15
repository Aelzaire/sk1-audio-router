# Audio Router for the Ugoos SK1

Automatic, per-app switching between the **HDMI** and **optical (S/PDIF)** audio outputs on the Ugoos SK1, with an optional night schedule.

The setup it was built for: a 5.1 system on HDMI and wireless stereo headphones on optical. Movies go to the headphones at night so nobody gets woken up, YouTube stays on the speakers, and anything else plays through both. Every app is configurable, and the outputs can be renamed if the setup changes.

Made for the TV remote (D-pad navigation, large focus rings) and also works with touch.

## Why this exists

The SK1 plays audio on HDMI and optical at the same time, and Android has no built-in way to pick an output per app. There's a second problem too: with surround turned on, the box sends **Dolby Digital (AC3) to optical as a raw bitstream**, and most wireless headphone base stations can only play stereo PCM. The result is silent headphones unless surround is turned off by hand, which then downgrades the speakers.

Audio Router does both jobs automatically, so you never touch the surround setting yourself.

## Features

- **Per-app output.** Each app can use the Default, optical only, HDMI only, or both. Select an app in the list to cycle through the options.
- **Default for everything else.** Unassigned apps, including the home screen, follow one setting (Both, unless you change it).
- **Night schedule.** Separate ☀️ Day and 🌙 Night profiles, each with its own per-app choices and default. You set the times in 15-minute steps, and the range can cross midnight. When night starts or ends while an app is already open, it switches right then.
- **Stereo for headphones.** In optical-only mode it sets Android's surround formats to *None*, so AC3 is decoded to stereo PCM for optical. Your normal surround setting is saved and put back when you leave that mode.
- **Lip sync for headphones.** If the optical device lags the picture, set a value once and the app applies it automatically whenever optical is the only output.
- **Custom names and icons.** Each port can be named after whatever is plugged into it, with an icon to match (speaker, headphones, home theater, soundbar, TV, earbuds, HDMI port, optical port). Six presets cover common setups, including a swapped one.
- **On-screen notice** for each switch (e.g. "🎧 Headphones", "🌙 Night: Headphones"). It can be turned off.
- **Diagnostics & tools.** One button collects a report for troubleshooting and saves it to Downloads, and a switch turns on ADB over Ethernet.

## Requirements

- **Ugoos SK1** on the Android 14 firmware (developed on the Ugoos Android 14 v2.x builds). Other Amlogic boxes with the same mixer control names may work, but they're untested.
- **Root turned on**: Settings → Ugoos Settings → Root.

## Install

1. Get `AudioRouter.apk` from the [Releases](../../releases) page, or [build it](#build).
2. Install it on the SK1, for example:
   - `adb install -r AudioRouter.apk`, or
   - copy it over (USB stick, Send Files to TV, network share) and open it in a file manager.

## First run

1. Open **Audio Router** and grant root if asked.
2. Press **Turn on background service**. The status dot turns green. (The app turns its own service on through root, so you don't have to dig through Android's accessibility settings.)
3. In the app list, select each app to choose its output: Default → optical → HDMI → Both.
4. Set **Apps not set here use** for everything you didn't choose.
5. Optional:
   - **Night schedule:** turn it on, set the times, then adjust the 🌙 Night tab.
   - **Outputs, icons & presets:** rename the outputs or pick a preset.
6. Use the **Switch now (test)** buttons to check each mode.

## How it works

The switch is done as root, using the Amlogic mixer (`tinymix`) and one Android setting:

| Mode | What it runs |
|---|---|
| Optical only | `tinymix 'Audio spdif mute' 0` · `tinymix 'Audio hdmi-out mute' 1` · `settings put global encoded_surround_output 1` (only when the optical device is set as stereo-only) |
| HDMI only | `tinymix 'Audio hdmi-out mute' 0` · `tinymix 'Audio spdif mute' 1` · restore your surround setting |
| Both | unmute both · restore your surround setting |

In optical-only mode the app also sets `vendor.media.audio.hal.ms12.pcmout` to your lip-sync value, and puts it back to `15` in the other modes. The Amlogic audio driver adds this number (in ms) to the latency it reports for PCM audio, and players like Jellyfin and YouTube time the picture from that. Lower values bring the sound earlier compared to the picture. On the developer's setup (wireless headphones on optical), `-75` lined up well.

The app saves your normal `encoded_surround_output` value (`0` Automatic, `3` Manual, and so on) before optical-only mode changes it, and puts it back afterwards.

An Android accessibility service watches which app is in front. To avoid switching at the wrong moments, it only reacts to apps you can open (or the home screen) and to their real screens. Permission popups, overlays and the volume panel are ignored. A timer checks the night schedule every 20 seconds.

### Notes from testing on the SK1

- The HDMI mute holds through seeking, new titles and force-closing apps.
- For E-AC3 (Dolby Digital Plus), the box always sends a stereo downmix to optical, because optical can't carry E-AC3. Plain AC3 is passed through as-is unless surround is set to None.
- Apps only check the surround setting when playback **starts**. If a switch happens mid-movie (for example when the night schedule kicks in), restart playback so optical gets stereo.

## Troubleshooting

| Problem | Try this |
|---|---|
| Background service shows "off" | Press **Turn on background service** again. If it still shows off, check that root is on in Ugoos Settings. |
| Root access shows "not available" | Turn on Settings → Ugoos Settings → Root, then reopen the app. If root is set to ask per app, approve the prompt. |
| Headphones are silent on some movies | That content is probably AC3 and surround wasn't set to None when playback started. Restart playback, and check that **Stereo-only device** is on for the optical output. |
| Speakers stay on after switching | Check that the app has a choice in the profile that's currently active (Day or Night). The status panel shows which one is in use. |
| Headphones lag the picture (or run ahead) | Outputs → **Lip sync value**. Lower numbers bring the sound earlier. Skip back a few seconds in the video after changing it. |
| No sound anywhere | Press **Both** under Switch now, or turn auto-switching off, which also unmutes everything. |

### Reporting a problem

The easiest way is in the app: **Diagnostics & tools → Run diagnostics → Save to Downloads**. Then attach the text file to a [bug report](../../issues/new?template=bug_report.md). No ADB needed.

The same screen has a **Network ADB** switch. It turns on ADB over Ethernet on port 5555, which Android's own "Wireless debugging" can't do because it requires Wi-Fi.

From a computer, the script version works too:

```sh
adb push tools/diagnose.sh /data/local/tmp/
adb shell su -c "sh /data/local/tmp/diagnose.sh"
```

It prints the mixer state, the surround setting, whether the service is on, the app in front, and Audio Router's saved settings.

## Uninstalling

Turn **Auto-switching** off first. That unmutes both outputs and puts your surround setting back. If you've already uninstalled, run this to reset everything:

```sh
adb shell su -c "tinymix 'Audio hdmi-out mute' 0; tinymix 'Audio spdif mute' 0; settings put global encoded_surround_output 0"
```

(Use `3` instead of `0` at the end if you had surround on Manual.)

## Build

No Gradle needed, just the Android command-line build tools:

```sh
BUILD_TOOLS=~/Android/Sdk/build-tools/35.0.0 \
ANDROID_JAR=~/Android/Sdk/platforms/android-34/android.jar \
KEYSTORE=~/keys/audiorouter.keystore KEYSTORE_PASS=yourpass \
./build.sh
```

- Use build-tools **35 or newer**. The `d8` in build-tools 34 crashes on class files from recent JDKs.
- Use JDK 17 or newer.
- **Signing keys are not in this repo.** Android only installs an update over an existing copy if it's signed with the same key, so keep your keystore safe. If `KEYSTORE` doesn't exist, `build.sh` generates a new key there.
- The icons are generated with Pillow: `python3 tools/make_output_icons.py` and `python3 tools/make_launcher_icons.py`.

## Project layout

```
src/com/sk1/audiorouter/
  RouterService.java    accessibility service: app in front, schedule timer, on-screen notice
  Router.java           settings, Day/Night profiles, schedule, and the root switch commands
  Root.java             runs `su -c` scripts with a timeout
  MainActivity.java     status, settings, schedule, Day/Night app picker
  OutputsActivity.java  output names, icons, presets, stereo-only toggle
  DiagnosticsActivity.java  read-only root probe saved to Downloads, network ADB switch
  Icons.java, Ui.java   icon set and shared TV styling
res/                    launcher icon, TV banner, output icons, accessibility config
tools/                  icon generators and diagnose.sh
```

See [CHANGELOG.md](CHANGELOG.md) for version history.
