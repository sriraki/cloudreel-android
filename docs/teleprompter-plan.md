# Teleprompter for cloudreel-android: plan

Status: draft. Main decisions made (18 Dec 2026); a few defaults below still to confirm. No code written yet.
Idea taken from a teleprompter app ad (features only, not its name, branding or look).

## What the app already has (main @ 220f762)

- **Stack:** Kotlin and Jetpack Compose (Material 3), Navigation Compose, minSdk 26 / target 35. One Activity, portrait-locked; the camera screen handles landscape itself.
- **Camera and recording (most of this can be reused):** `ui/streamer/CameraSession.kt` wraps CameraX 1.4.1: preview, video recording with pause, resume, stop and mute, and switching cameras without stopping the recording. Also zoom, exposure, white balance, focus and torch.
- **Camera screen:** `ui/streamer/StreamerScreen.kt` (~750 lines) and `StreamerViewModel.kt`. Reporter modes Live and Store (Store just records to the phone); meetings for host and guest. The timer lives in `StreamerUiState`.
- **Saved videos:** mp4 files in `Download/CloudReel/<folder>`, one folder per kind (`RecordingFolder` enum: Stream live, Host sessions, Joined meetings, Recordings). The Recordings screen has a scrollable tab per folder with share, delete and upload. Upload is still simulated. Adding one folder gives a new "Teleprompter" tab for free.
- **Android 8–10:** recordings stay in the app's own folder, not `Download/CloudReel`, because that needs the storage permission there (`StreamerViewModel.kt:52`). Teleprompter recordings inherit this.
- **Scripts or projects:** nothing exists. Settings are saved as JSON text in SharedPreferences + Gson. DataStore is a declared dependency but unused.
- **AI calls:** none. The app's only network call is sign-in.
- **Microphone:** `MicLevelMonitor.kt` reads the mic itself but is deliberately not used while CameraX records audio. While recording, CameraX already reports the mic level (`StreamerScreen.kt:347`), which pause-when-silent can use.
- **Home screen:** two sections, "Studio" (Join meeting, Start as host) and "CloudReel Go" (Stream live, Relay). Stream live needs sign-in.
- **Web simulator:** `index.html` on GitHub Pages has been kept in step with the Android screens.

## Decided

| # | Decision | Answer |
|---|----------|--------|
| 1 | Own screen or inside the camera screen | **Inside the existing camera screen** (`StreamerScreen.kt`) |
| 2 | Recording shape | **Both: the user picks upright 9:16 or broadcast 16:9** |
| 3 | Scroll | **Fixed speed (words per minute) plus pause-when-silent** in v1; word-matching voice following later |
| 4 | Sign-in | **No sign-in needed** for the teleprompter (changed after review). Stream live itself still needs sign-in; a host can use scripts signed out |
| 5 | Who gets it | **Reporter (Store and Stream live) and meeting host.** Not guests, not relay phones. Front camera only: on the back camera the script hides with a short note and comes back where it left off. |

## How it would fit

1. **Scripts screen:** a "My scripts" grid, a "New script" sheet and a simple editor (new empty, paste, from clipboard, import TXT).
2. **Script on the camera screen:** an overlay on `StreamerScreen`, front camera.
   - About 4 lines show at once. The line being read is bright, read lines fade, upcoming lines are dim, small markers at both edges of the reading line.
   - **Portrait (9:16):** script at the top, under the lens. The quality / camera / mic dropdown row (`StreamerControls.kt:280–296`) sits there today, so it collapses or moves down while a script is showing.
   - **Landscape (16:9):** script on the side where the front lens is (left or right, depending on how the phone is turned).
   - Speed in words per minute with an estimated length ("about 2:10 at 130 wpm"); tap to pause; sliders for speed, text size and lines shown; drag the script to skip back or ahead; choose a starting line; short pause at paragraph breaks; rehearse (scroll without recording).
   - **Pause-when-silent:** while recording, the scroll holds when the CameraX mic level stays low for a moment and resumes when you speak. No second mic reader, no speech recognition.
   - Scroll starts, pauses and stops with the recording; 3-2-1 countdown before it starts; a lens flip keeps the position.
3. **Recording wiring (needs care, because it's inside the camera screen):**
   - Today the timer and "recording" state start only for Store clips (`StreamerScreen.kt:345`), and only a Store clip ends the session when it finishes (`StreamerViewModel.kt:241`). Both need to cover the new Teleprompter folder too.
   - New `RecordingFolder.TELEPROMPTER("Teleprompter")`.
   - The 2-hour demo time limit still applies unless we change it.
   - Stream live must keep working exactly as today; this is the main risk of the inside-the-camera-screen choice.
4. **Host sessions (Start as host):**
   - The host screen uses its own bars (`MeetingBars` in `HostSessionUi.kt`: top pill, bottom bar), not the reporter controls and More tools. A "Script" button goes on the host's bar.
   - Same script overlay, under the top pill near the lens, kept clear of the waiting-guest banner and the invite card. Hiding the bars (tap) leaves the script showing.
   - Recording is optional in a meeting, so the scroll is **not tied to record**: the host starts and pauses it with a play/pause on the script. If the host is recording, pause-when-silent works the same way; when not, the scroll is fixed speed or moved by hand.
   - Host recordings stay in the **Host sessions** folder; the Teleprompter folder is for reporter Store clips.
   - Guests never see the host's script (it's local to the host's phone).
5. **Where you start it:**
   - Home entry "Record with script" (behind sign-in): My scripts → camera in Store mode with the script.
   - "Script" tool in the reporter camera's More tools (Store and Stream live).
   - "Script" button in the host's meeting bar.
   - Not shown for guests or relay.
6. **Folders by mode:** Store with a script → Teleprompter; Stream live → Stream live (as today); host → Host sessions (as today).

## Pieces and rough effort

| Piece | v1? | Rough effort |
|---|---|---|
| Script storage, scripts grid, editor (new empty, paste, clipboard) | v1 | 1.5–2 days |
| Import a TXT file | v1 | 0.5 day |
| Script overlay, fixed-speed scroll, controls, skip/start line/rehearse | v1 | ~2 days |
| Portrait and landscape placement, moving the dropdown row | v1 | ~1 day |
| Camera wiring: countdown, scroll follows record/pause, Teleprompter folder, timer fix, sign-in gate, Home + More tools entries | v1 | 1.5–2 days |
| Pause-when-silent | v1 | ~1 day |
| Host session: Script button in the meeting bar, overlay placement around the meeting UI, play/pause not tied to record | v1 | 1–1.5 days |
| Back-camera hide/restore rule | v1 | ~0.5 day |
| On-phone testing (OnePlus) and unit tests for the timing maths; regression check of Stream live, Store, host, guest | v1 | ~1 day |
| Web simulator mirror | v1 (default) | ~1 day |
| Import DOCX | later | ~1 day |
| Import PDF (needs an extra library) | later | 1–2 days |
| Word-matching voice following | later | 1–2 day test on a real phone, then 3–5 days |
| AI script generation | later | needs a server endpoint (1–2 days) plus ~1 day in the app |
| "Speak your idea" | later | ~1 day after AI generation exists |

**v1 total: about 11–12 days**, including the host session and the simulator.

Scripts are stored as one JSON file per script in the app's private storage (Gson, like settings); no new database library.

## Defaults still to confirm

These had no preference given; the plan uses the recommended default unless you say otherwise.

- **Script sources in v1:** new empty, paste, clipboard, TXT. DOCX, PDF, AI and voice later.
- **Where recordings go:** new `Download/CloudReel/Teleprompter` folder with its own Recordings tab.
- **Entry points:** Home entry + Script tool in the reporter camera's More tools + Script button in the host's meeting bar (as above).
- **Languages:** anything Android renders, left-to-right only in v1 (English, Hindi, Telugu and so on); words per minute counts space-separated words. Right-to-left (Urdu, Arabic) later.
- **Web simulator:** mirror the new screens in the same change.
- **Android 8–10:** keep today's behaviour (app's own folder) rather than asking for the storage permission.

## Built (committed in 8d85642, later changes below)

The first build had a Home section and a full-screen My scripts page. After review it was reworked: there is no separate teleprompter, only an icon on the two camera screens and a drawer.

- **Where it is.** Stream live: a teleprompter icon in the right-hand column, directly above the QR code. Start as Host: an icon in the meeting's top bar, left of Switch camera. Each lights up while a script is on screen. Guests and relay phones don't get it. Both camera tours have a Teleprompter stop.
- **The drawer.** Tapping the icon slides a drawer up over the camera; the stream or meeting keeps running underneath. Top: speed (words a minute), text size and "Pause when you stop talking", saved for next time. Then New, Paste and Import .txt, and the saved scripts with word count and reading time. Tapping a script puts it on screen and closes the drawer; the pencil opens the editor inside the drawer. Remove script takes it off.
- **The text, as in the Slate video.** No card and no buttons on it: plain white text straight over the camera, just under the lens, with a soft dark fade behind it. 5 lines upright, 3 sideways on the lens's side. The two reading lines are bright white with small white arrows at both edges; lines already read turn grey above them and the next line is grey below; the top and bottom lines fade out. The scroll is smooth, with a short breath at each paragraph.
- **How it moves.** Stream live: a 3-2-1 countdown when you go live, pause and resume follow the stream, and stopping goes back to the top. Before going live you can tap the text to try it; going live starts again from the first line. Host: tap the text to start or pause. A small pill under the text says what it's waiting for (start, paused, waiting for your voice, end of script).
- **Removed:** the Home Teleprompter section, the Record with script flow, the My scripts page, the Teleprompter recordings folder, and the Script tile in More tools. Recordings go to the folders they always went to.
- **Front camera only.** On the back camera a short note shows in the script's place, and the script keeps its place.
- **No sign-in.** The teleprompter works for anyone who reaches the camera; scripts stay on the phone. Stream live still asks for sign-in as before.

Files: `ui/teleprompter/` (models, script store, the drawer in `ScriptsSheet.kt`, the text in `TeleprompterOverlay.kt`), plus changes to the camera screen, the Stream live controls, the meeting bars and the tours. The web simulator mirrors the icons, the drawer and the text.

Checked on the emulator: the icon above the QR code, the drawer over the live camera and over a meeting, picking a script, the back camera note, the countdown and scroll when going live, pause holding the script, stop sending it back to the top, landscape, and the host's icon, drawer and tap-to-start. Unit tests pass (50).

Still to check on a real phone: which side the lens is on in landscape, pause-when-silent with a real voice, and long scripts at the largest text size.

## After review (committed in 7143332)

- **Countdown:** the 3-2-1 is now big in the middle of the screen ("Script starts in", 120 sp), each number zooming in inside a ring that empties over its second.
- **Script position:** in portrait the script sits 16 dp higher, closer to the lens; the quality row moves up with it.
- **Controls during a take:** with a script on, once a broadcast or recording starts only the picture and the script stay on screen. A double tap brings the controls back (even with "Double tap hides controls" off), and they come back by themselves on Stop.
- **Recordings:** tapping a clip opens a full-screen preview (play/pause, ±10 s, seek bar, details, Share / Upload / Delete, swipe for the next clip). The list shows a thumbnail with the length, when it was recorded, size and upload status, with Date, Upload and Sort filters. Clips are registered with Android's media index so Files and Gallery show them.

## Script at the lens, controls in place

These replace the script position and controls rules above.

- **The controls never move for the script.** In portrait the script sits just under the meeting audio, quality, camera and mic row, and slides up to the lens whenever the controls are hidden.
- **While reading** (live or recording, front camera) only the picture and the script show. A double tap shows or hides the controls.
- **The controls come back by themselves** when the last line reaches the reading line, and on pause, stop or the back camera. Tapping the ended script starts it again and hides them; pausing and resuming after the end doesn't start it over.
- **Pause when silent** no longer holds the script once its last line is in view, so a reader who has finished isn't left waiting for the controls.
- **Stop** ends the broadcast at once when the script has ended. Before that, and from Back, it still asks.
- **Four lines** upright instead of five: one read, two bright, one coming. Meetings keep five; landscape keeps three.

## On a tablet

- **The dark fade behind the script** runs edge to edge when upright, also where the text itself stops short of the edges. In landscape it covers the lens's half and softens out at both sides.
- **Text size** has its own settings on a tablet (shorter side 600 dp or more): 48 upright and 40 sideways to start with, up to 72. Phones keep 26, up to 36.
- **Orientation:** a chosen 16:9 or 9:16 now holds even when the device's auto-rotate is on. Each visit starts on Auto with auto-rotate on, and upright with it off.
- **System bars** are dark on the splash, the camera, in meetings and on the clip preview.
- **Home, sign-in, meeting entry, device setup and relay** keep their buttons and fields in a centred column of up to 560 dp.
- **Stream live shows exactly what is recorded** on a tablet, with black around it. A phone still fills its screen.
- **Stream live controls** are a quarter bigger on a tablet, and keep room for Android's status bar, which comes up for a few seconds whenever the camera starts.
- **On every device:** there is room under the script's last line for Telugu and Hindi marks, and while connecting the hint says "Starts when you're live".

## Next to the camera, and following the reader

- **Finding the camera:** a hole or notch in the screen tells the app exactly where the front camera is, also in a corner and when the device is turned. A camera in the border can't be found, so the teleprompter drawer then shows "Script position": top left, top centre, top right, left side or right side, chosen separately for upright and sideways. It starts at the top centre, or on a phone held sideways, beside the camera.
- **Placement:** under a camera at the top, moved towards a corner one, or beside one at a side with the line being read level with it. Lines are centred. Controls stay where they are; the script makes room while they show.
- **Six lines:** two read, the one being read and three to come. Four on a phone held sideways.
- **Follow-through:** words turn light blue as they're read, at the speed in words a minute (a long word takes longer than a short one), and wait when the reader stops talking.
- **Countdown:** sideways it goes to the free side, so it doesn't cover the script.
- **Later:** following the reader's own voice. It needs Android 13 or newer and a test of how well Telugu is understood while recording.

## Sideways on phones and tablets (whole app)

- **Turning:** every screen turns with the device when its auto-rotate is on, and stays put when it's off. Meetings always turn. Stream live keeps its Rotate button and 16:9 / 9:16 choice, and with auto-rotate off it opens the way the screen already is.
- **Phone sideways:** two columns, information or fields on one side and buttons on the other. Home shows all four buttons. Share mobile data has its text and name on the left, the code and QR on the right. Recordings puts folders and filters in one row.
- **Wide screens:** Settings has two columns. Recordings shows clips in two columns from 780 dp, so also on an upright tablet and a large phone held sideways. The clip preview has the video on the left and its details and buttons on the right.
- **Turning keeps your place:** typed text and the playing clip carry on.
- **Meetings:** names sit above the bottom bar while it shows, so "You" no longer runs into "Camera".
- **Not changed:** the splash. A smaller logo showed the edges of its video. The web simulator still turns only its camera.
