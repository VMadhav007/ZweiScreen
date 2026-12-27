# ZweiScreen page editor

Open [the editor](http://127.0.0.1:8766/) on your PC. It starts with the bridge. Open ZweiScreen on the connected phone when switching computers. The editor loads the phone’s layout over USB or paired Wi-Fi. While disconnected, it opens the last layout saved on that PC.

1. Drag page names to reorder them, or focus a page and press Shift with an arrow key. Rename or hide built-in screens. Select Dock to customize its buttons. Keep one to eight pages visible. The first visible page opens when a new layout loads.
2. Select **New grid page**. The 8 × 4 grid guides placement. Pull an edge or corner to resize. Moving and resizing snap to nearby grid lines and widget edges. Green guides show the alignment. For exact spacing, enter **Left**, **Top**, **Width** and **Height** in cells. Arrow keys move by 0.01 cell, or hold Shift for 0.1. Drag an empty cell’s edge or select **Placeholder** to reserve space, then click it to choose a widget. Empty placeholders stay invisible on the phone. Swipe down on the dock to expand the whole panel and up from the bottom to bring it back. Use **Hide dock** and **Show dock** to preview both sizes.
3. Click **Refresh phone** to save and apply your changes over USB or paired Wi-Fi. Open ZweiScreen within one minute. **Save layout** saves on the PC only. You can also refresh from the phone’s three-dot menu. Layouts are fetched only on request. The app stays in landscape. Turn the phone 180° to switch sides. Swipe from the edge to reveal Android controls temporarily. You can close the browser tab after saving. The phone caches the last layout. Desktop actions and live PC readings need the bridge.
4. **Export** downloads the current draft as JSON. **Import** loads a validated draft. **Restore defaults** brings back the original six tabs. Save to apply either change. The PC stores the shared layout in `~/.zweiscreen/layout.json`. If the layout changes while you have unsaved edits, export your draft before reloading the editor. App launch targets are configured separately on each PC.

If **Refresh** asks for an update, install the latest APK and rerun the desktop installer.

The editor listens only on PC loopback port 8766. Only the bridge port 8765 is forwarded over USB. Custom buttons use existing desktop shortcuts, including lock and display controls. Check imported labels and actions before saving.

### Dock buttons

Select **Dock** and click a button. Choose a **Button action** from desktop shortcuts, playback controls or ZweiScreen pages and tools. Drag one button onto another to swap them, or use **Swap with position** to reach a different row. Scroll inside the Dock preview with a mouse wheel, trackpad or touch gesture. **Next** and **Previous** move three rows at a time. On a keyboard, focus a button and use Shift with an arrow key to swap it with a neighbor.

Choose **Background** to set a wallpaper for the selected button. Check **Apply to all Dock buttons** before choosing a design to update every occupied slot. Choosing a background saves the current button order. Backgrounds move with their buttons when swapped. Choose **Default** to remove a wallpaper.

**Clear** leaves a gap. **Add button** selects a free position. Choose an action, save the layout and tap **Refresh** on the phone. The reset arrow beside **Dock button** returns to automatic ordering. These changes only affect the Dock page.

### Clock settings

The phone opens Clock fullscreen. Swipe vertically to change faces, long-press to open settings or tap to toggle navigation. In the editor, select the built-in Clock page. Choose World map, Analog, Flip, Seconds Ring or Kubeon. Choose one of 14 swatches, use the color picker or type a six-digit hex value. The same picker appears when you select a Time widget. Changing only the color while using phone settings leaves the phone’s clock face, brightness and time format untouched. Adjust brightness, 24-hour time and seconds where supported. The preview illustrates your choices. Choose **Use this preview** to apply the starting values unchanged.

Choose **Refresh phone**. Each refresh reapplies your saved clock settings. While connected, selecting a color on the phone updates the saved PC color and open previews. An unsaved web color takes priority in the editor until you undo or save it. To clear PC overrides, click the reset arrow beside **Clock settings**, save and refresh. This leaves the current phone settings in place.

### Switching faces on the phone

Swipe up for the next face or down for the previous face inside **Now playing**, **Open Music**, **Time** or **Date**. The phone remembers each selection. A 2 × 2 square shows all the artwork. Resizing changes the available space and keeps the selected face. The editor shows sample artwork and lets you choose the starting face.

The spinning case rotates its printed disc during playback and pauses with the song. Its tray and highlights stay fixed. The other music gestures work on all four faces.

Date and Time offer the original face plus Blue blocks, Circuit calendar, Blue capsules, Orbit analog, Coral capsules and Red weekday. Open **⋯ → City** on the phone to search for a place or opt into approximate location. Weather faces use Celsius. Sunrise uses the forecast location's time zone. A dash means the reading is unavailable. Search and weather data come from [Open-Meteo](https://open-meteo.com/). No location permission is needed for manual search.

### Custom widgets

Select a widget and choose **Background** for the original style, the volume and brightness controls’ gingham design, or one of 14 wallpapers. Clock, media and album widgets keep their own artwork. Use **Accent color** for text and icons on a pattern. In **Widget frame**, set **Roundness** to zero for square corners or increase it for rounded corners. Adjust border width and color independently.

Tap **Wi-Fi** or **Bluetooth** to toggle it on the PC. An active button changes color. Hold it to find networks or devices, or open desktop settings when scanning is unavailable.

- **Music → Playback slider** shows elapsed and total time. Tap the round button to play or pause. Drag along the bar to preview a time and release to seek. Seeking requires a player that reports a duration and supports seeking. Both orientations and widget backgrounds are available.
- **PC controls** offers **PC volume** for the default audio output and **PC brightness** for the built-in display. Select the checked pill and choose **Widget orientation → Vertical** or **Horizontal**. The editor swaps the frame dimensions and finds the nearest available position. If the slider cannot fit, shorten it or make room first. Keep the long side at least twice the short side. Slide and release to apply. Tap the speaker to mute or restore, or tap the sun to dim or restore. A dash means the PC has no available control. Brightness uses Linux systemd-logind or Windows WMI. External displays keep their separate Monitor controls.
- **Music → Lyrics** opens fullscreen lyrics from the grid. Press Back to return to the grid.
- **Music** tiles show album art when the desktop player supplies it. Choose **Music face** on each **Now playing** or **Open Music** widget. Choose Jewel case, Spinning case, Album cover, Vinyl or one of four cassette designs, then click **Refresh phone**. The preview uses sample artwork. The phone displays the current track. **Widget frame** applies to all music faces. Maximum roundness makes a square circular and a rectangle pill-shaped. Tap either album tile to play or pause. Swipe left for the next track or right for the previous one. Press and hold **Open Music** for the full player.
- **Time** fills the entire tile with Kubeon digits on a transparent background. Resize the tile to adjust the proportions. It uses the clock’s color, brightness and hour format. Tap the digits on the phone to open Clock settings. **Open Clock** shows the fullscreen face. Stopwatch, Alarm and Pomodoro have separate shortcuts under **Timers**.
- **Media** displays the same library as the full page. Resize it to fit your layout. On the phone, swipe up or down inside the tile and tap to add, choose or delete files. Hold the media to crop it in fullscreen. Drag and pinch to frame it, then save. For PC media, hold the widget in the editor or choose **Adjust crop**, then **Apply crop** and **Refresh phone**. Cropping preserves the original. By default, a 2 × 3 tile shows the entire image. Other sizes crop the edges to fill the tile. Videos stay muted. **Media library** opens the manager directly and **Open Media** takes you to the regular page. The PC preview can only show files staged on the PC.
- **Monitor** opens monitor controls or applies one of eight supported presets. Select a placed preset and use **Monitor preset** to change it. These buttons change your display immediately when tapped on the phone.

### Editor controls

On narrow screens, scroll the page list sideways and open **Tools** for the library, wallpaper brightness, import, export and restore controls.

Use the sun or moon in the toolbar to change the editor theme. The browser remembers your choice independently of the phone. Built-in previews are illustrations, and widget readings are examples. The expand button enlarges the preview. On narrow screens, swipe horizontally across the phone background to see more. Press Escape to leave the enlarged view.

Select any empty + cell to add a widget. Search by widget, category or shortcut name, then press Enter to add the first match. With a tile selected, use the arrow keys to move it, Delete to remove it and Escape to return to page settings. Use Ctrl+Z to undo, Ctrl+Shift+Z to redo and Ctrl+S to save. On a Mac use Command in place of Ctrl. Open **Keyboard shortcuts** below the preview for a quick reference.

### Send backgrounds and media from your PC

Open [the editor](http://127.0.0.1:8766/) and choose **Background & media**.

1. Choose **Background library**, **Media library** or **Both libraries**. Leave **Display the first file after Refresh** checked to select the first upload. Uncheck it to add files without replacing your current selection.
2. Click **Add files from PC** and choose one or more JPEG, PNG, GIF, WebP or MP4 files, up to 1 GiB each. For video, use a phone-compatible codec such as H.264 in MP4. Files save on the PC independently of the page layout.
3. Select **Refresh phone** with the bridge connected. Keep the phone connected while files transfer. Retry Refresh after an interruption. Completed files stay on the phone for offline playback.
4. Use **Set background**, **Show in Media** or **Use plain background** in the editor to request a new selection. Click **Refresh phone** again. A later manual selection on the phone stays in place until you send another selection from the PC.

The PC collection contains only files added from this computer. Phone originals stay on the phone. The editor receives a preview of the active background as described below. **Remove** deletes the staged PC copy and cancels future transfers of that file. It leaves the original file and existing phone copies in place. Delete a phone copy using its on-device library. The PC stores the collection in `~/.zweiscreen/art`. The collection is separate from JSON layout exports and applies to any phone that refreshes through this bridge.

The bridge sends file information only on manual Refresh. Transfers use bounded buffers and SHA-256 verification. Both libraries can share one file. The editor reads previews only on request. The same transfer implementation runs on Linux and Windows without a platform-specific media service or a background file watcher.

### Follow the phone background in the editor

Use **Wallpaper brightness** to adjust the background on all pages independently of clock brightness. Click **Refresh phone** to apply it.

With the bridge connected, changing the background in ZweiScreen updates the web layout preview automatically. The app checks the selection at startup and when it changes. The visible editor listens for changes without polling. If you changed the background while disconnected, reconnect and tap **⋯ → Refresh** on the phone.

For a background already staged on the PC, the phone sends only its ID. Otherwise it sends a small JPEG preview, including a single frame for video. The bridge keeps only the latest report in `~/.zweiscreen/phone-wallpaper.json`. Choosing plain replaces the previous preview. Layout downloads still require manual Refresh.

### Add your own applications

In the PC editor, choose **Apps & websites**. Search installed applications, select a result, adjust its shortcut name and click **Add shortcut**. You can also paste an absolute path to an executable, a Linux .desktop launcher or a Windows .lnk shortcut. Use the path alone, without quotes or arguments. Linux discovery uses python3-gi and desktop launchers use gio.

The automatic Dock picks up registered apps automatically. For a customized Dock, select the new app in Button action. For a custom grid, click an empty cell, choose the new shortcut under **Desktop shortcuts** and click **Refresh phone**. To unregister an app, remove its tiles, save the layout and use **Remove** in **Apps & websites**. This leaves the installed application untouched.

App paths stay on the PC in `~/.zweiscreen/applications.json`. Exported layouts contain shortcut names only. Register the same names on another PC before importing the layout.
