# ZweiScreen

ZweiScreen uses Kotlin and Jetpack Compose on Android 8.0 (API 26) or later. The package name is `com.vmadhav007.phonedeck.nativeapp`. The installation ID stays the same so signed updates retain settings and media. Connect the phone to the desktop bridge with a USB data cable and authorize debugging.

See the [setup guide](../docs/guide.md) for USB and desktop controls. Allow notifications for timers and alarms. On Android 12 and later, enable Alarms & reminders for precise delivery. Reopen the app and reschedule alarms after a reboot.

The signed release pairs over authorized USB. Unplug to use the same private Wi-Fi network and reconnect for USB priority. See [automatic connection setup](../README.md#connect-your-phone).

## Controls

Tap the transparent Time widget to open Clock settings. The Clock page and Time widget share a color. Choose it on the phone or in the desktop editor, then click Refresh phone in the editor to apply desktop changes.

On a custom grid, swipe up or down inside a Media tile. Tap it to open the shared Media library. Videos play muted inside a tile. Use Open Media for fullscreen playback with audio. Clock tools and monitor presets can be placed separately in the [editor](../docs/editor.md).

Swipe horizontally between screens. Drag the bottom dock down to hide it and swipe up from the lower edge or tap the grip to restore it. Use **…** for theme and wallpaper. Long-press supported Dock tiles for devices and settings. Some actions affect the PC immediately.

Tap either album tile to play or pause. Swipe left for the next track or right for the previous one. Press and hold **Open Music** for the full player. [Customize the clock and tile colors in the editor](../docs/editor.md#clock-settings).

Drag the playback slider in Music to seek. Use Android Back to leave lyrics. Swipe vertically on the clock to change faces. Long-press the fullscreen clock to change its settings. Add Stopwatch, Alarm and Pomodoro as shortcuts in the editor. In Media, import images or video using the folder. Swipe vertically to browse, expand to play and tap to exit. Media video includes audio. Wallpaper video is muted. Deleting a library item removes its private copy. Metrics has a right-hand rail for graphs, process groups and the touchpad. Tap with two fingers or in the bottom-right region for right click. Move two fingers to scroll.

### Clock faces

Swipe vertically or open Clock settings to select World map, Analog, Flip, Seconds Ring or Kubeon. Kubeon displays hours and minutes. Removed face selections open World map.

### Lyrics

Tap Lyrics in Music. Swipe left or right away from the edges to skip tracks, or tap the center to play or pause. Swipe up to cycle through Constellation, Space, Pop, Orbit, Aura, Cover and Poster. Swipe down to go back one style. Android Back returns to Music. The last style is saved. Poster pairs Prompt Black with Barlow Condensed SemiBold for connecting words. Cover shows album art. Other modes use synchronized lyrics from the desktop bridge and estimate individual beats for line-only timing. Animation stops while paused or offscreen. The Android renderer uses a smaller glow texture and capped frame rates for older phones.

Typography Kubeon by Aexcos. World map uses AKONY by Vladimir Klenov. Seconds Ring uses Super Blocky. The bundled font notices are in the app assets.

## Build and sign

Use JDK 17 or 21, Android SDK platform 35 and Build Tools 35.0.0. Set ANDROID_HOME or create an ignored local.properties with sdk.dir pointing to the installed SDK. The Gradle 8.11.1 wrapper resolves Kotlin, AndroidX and OkHttp from standard Maven repositories. No JavaScript toolchain is used.

```sh
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease
```

The debug application has a separate .qa suffix and a device-test runner. Release uses R8 and resource shrinking. Its output is under app/build/outputs/apk/release. The supplied APK uses a dedicated local release key. Keep release.jks and signing.properties together, private and backed up outside source control. The matching key is required for future in-place updates. A checkout without those files builds an unsigned release. To create a fresh identity in a new checkout, run the following once with a new password.

```sh
umask 077
keytool -genkeypair -keystore release.jks -alias phonedeck -keyalg RSA -keysize 3072 -validity 10000
```

Create signing.properties containing the following values, using the same password for the store and key.

```properties
storeFile=release.jks
alias=phonedeck
password=REPLACE_WITH_LOCAL_PASSWORD
```
