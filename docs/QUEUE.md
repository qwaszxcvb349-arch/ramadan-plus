# QUEUE — what is left on the wrapper, in the order it should be done

This is the build agent's own queue for the Android wrapper. Each item is one stretch of work: it
starts and ends inside a single run, and it ends with something a person can look at — a frame, a log
line, or a file. Page work (screens, text, counts, the family section) belongs to the web agent and is
not listed here.

The rule that orders this list: anything that could make Ahmed see a broken app comes before anything
that only makes the app nicer, and anything already shipped but unproven comes before anything new.

## Ready now

1. **The release frame.** Install the release APK over the debug one on the emulator, open it, keep the
   home screen with the prayer times. Done when the frame shows the home screen and the page build
   line is in the evidence file. (In flight.)
2. **«اختار مدينتك» frame.** The widget's empty state has never been photographed: the first-run modal
   swallowed the screen every time. Dismiss it, clear the city, open the preview, shoot. Done when the
   frame shows four shapes saying «اختار مدينتك» with no times.
3. **The two family screens inside the APK.** «رفيق الختمة» and «لوحة الإنجازات» open from «العائلة»,
   and the device script has never found them. Fix the tap path (scroll the family screen first, tap by
   text, fall back to the row's own label), and keep one frame of each. Done when both frames exist and
   show server data, not an empty state.
4. **A real prayer, not a test.** Every adhan proof so far rang the "Test" path. Set the phone's clock
   or the place so a real Fajr lands two minutes out, let it ring with the app closed and the screen
   off, and keep the notification dump plus the started-player line. Done when the notification names
   the real prayer.

## After that

5. **«قف» from the notification.** Tap the stop action on the dhikr notification while it is reading and
   prove the voice stops mid-sentence (the log line, not a guess).
6. **The interval survives a reboot.** Set the repeating dhikr, reboot the emulator, and prove the next
   ring still lands (`rearm` at boot). Done when a ring happens after the reboot without opening the app.
7. **The four permission screens.** Call `openPermission` for each kind and prove the right system
   screen opens for notifications, exact alarms, battery and sound. Done when there are four frames or
   four dumpsys lines naming the screen.
8. **Offline.** Open the app with the network off and prove it shows the offline page rather than a
   blank WebView. Done when a frame shows it.
9. **Doze.** Put the emulator in Doze, arm an adhan twenty minutes out, and prove it still rang on time.
   Done when the ring time is within a minute of the armed time.

## Not this agent's

- The family section, the khatma companion, the achievements board, the settings layout, the daily
  message, the assistant's answers: web agent.
- Publishing the site or the APK URL: web agent, on main's word.
- Anything that spends money or creates an account: needs Ahmed's approval first.
