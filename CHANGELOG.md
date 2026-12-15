# Changelog

## 1.4
- **Lip sync for the optical output** (Outputs screen). Sets how much latency the box reports for PCM audio (`vendor.media.audio.hal.ms12.pcmout`), so players hold the picture back to match the headphones. It's only applied while optical is the only output, and the normal value (15) is restored otherwise.
- Network ADB now comes back after a restart. The background service turns it back on, because Android doesn't keep the port setting.
- Diagnostics report includes the current lip-sync value.

## 1.3
- **Diagnostics & tools** screen. It collects the audio driver's delay/latency options, properties, mixer state and AudioFlinger latency as root, read-only, and saves the report to Downloads.
- **Network ADB** switch: turns on ADB over Ethernet or Wi-Fi on port 5555 (no pairing code needed), and it stays on after a reboot. Useful because Android's own Wireless debugging needs Wi-Fi.

## 1.2
- Night schedule with separate Day and Night profiles (per-app choices and default for each). Switches at the set time even if an app is already open.
- "Copy Day → Night" button. The Night profile starts as a copy of Day the first time the schedule is turned on.
- Outputs screen: rename the HDMI and optical outputs, pick icons (speaker, headphones, home theater, soundbar, TV, earbuds, HDMI port, optical port), and six presets.
- "Stereo-only device" toggle for the optical output, so a Dolby-capable device can be used on optical later.
- Output icons in the app list, test buttons and on-screen notice.

## 1.1
- New **Both** mode: nothing muted, normal surround setting. This is now the default for apps not in the list.
- Speakers mode now also mutes the optical output.
- On-screen notice is drawn as an accessibility overlay, because the SK1 firmware hides regular toasts.

## 1.0
- First release: switches between HDMI (speakers) and optical (headphones) based on the app in front, using root.
- Headphones mode sets surround formats to None so AC3 reaches optical as stereo PCM.
- App picker, default output, test buttons, self-enabling background service.
