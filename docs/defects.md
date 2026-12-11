# Defects found in the app-wide review

Opened 2026-12-11 from a pass over every screen at the phone viewport in both themes, photographed
at the top and at the end of the scroll. Each row says what was seen, where the evidence is, and
what state it is in. A row leaves this list only when a device frame shows the fix and the
neighbouring screen still looks right.

| # | Screen | What is wrong | Evidence | State |
|---|--------|---------------|----------|-------|
| D1 | Bottom bar (every screen) | At a large system font the seven slot labels wrapped to two lines and were clipped by the bottom of the screen: «الرئيسي ة», «المساعد» split, «المحادثات» cut. That frame is from the fixed-height Material bar with seven items in it. | `screenshot-prayer-large-font-long-city.png` (a239260) | fixed in 9fcfcaa by the custom bar, and closed by the same frame name on 4187b77: seven labels, one line each, none clipped, the bar above the gesture bar |
| D2 | Home | The first of the eight elements in the specification, the profile block, is missing: the screen opens straight on the date and the greeting. | `screenshot-home.png` (a239260) | open, and blocked on a fact rather than on work: the only name and friend code the app has come from the account endpoint (`IdentityViewModel.load` -> `data.accounts.me()`), which on 2026-12-11 is the server that cannot create or delete an account. A block that renders «تعذّر تحميل بيانات حسابك» above the greeting on every open would make the home worse, so the block waits for a local identity the app can trust offline. |
| D3 | Home | The daily supplication was «دعاء ليلة القدر» on 11 December: a real text with its real citation, shown out of its season, because the card was picked by day of year out of a three-item Ramadan list. | `screenshot-home-bottom.png` (a239260) | fixed in 138abb1: the pool comes from the bundled catalogue, filtered by season first |
| D4 | Adhan | With the exact-alarm permission refused the alarm is inexact and the system may also refuse the background start of the playback service. The refusal was uncaught, so the adhan could be silent rather than late. | code: `AdhanPlaybackService.start()` | fixed in 78bfa9e: the refusal falls back to the ringing notification |
| D5 | Adhan | The notification that accompanies the adhan had no stop control: swiping it away left the sound running and the only way out was to open the app. | code: `AdhanNotifier.build()` | fixed in acf34aa: «إيقاف الأذان» stops the sound and takes the notification with it; asserted on a device in `AdhanPlaybackServiceTest` |
| D6 | Account tab | Eleven identical cards with no grouping and no icons, in an order that puts «المحادثات» first and «شروط الاستخدام» last. Legible, but it does not read as a screen with sections. | `screenshot-account-tab-bottom.png` (a239260) | open, layout tier |
| D8 | Home | The fourth element in the specification is the countdown to the next prayer. It exists and ticks, but it disappeared in the state the screenshot caught: after the day's last prayer the card said «انتهت صلوات اليوم» with no number at all, although tomorrow's Fajr is a known time. | `screenshot-home.png` (a239260) against `prompt.txt` lines 158-167 | fixed in the same commit as this row: the day-done card now counts down to tomorrow's Fajr |
| D7 | Quran page | The page controls under the player bar («الصفحة السابقة», «علامة», «الصفحة التالية») render as bare text with no visible button shape, so they read as labels rather than controls. | `screenshot-mushaf-page1.png` (ad5e1d3) | open, layout tier |

## Not defects, checked and cleared

- The end of the home scroll clears the bottom bar; nothing is clipped there.
- The end of the account tab clears the bottom bar.
- `screenshot-prayer-times-bottom.png` is a mid-scroll frame, not the end of that screen. It proves
  nothing about clipping either way and is not counted as evidence.
