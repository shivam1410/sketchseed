# Changelog

What changed in Sketch Seed, newest first. Every version installs over the one before and
keeps your sketches. Dates are UTC.

## [2.12.0] - 2026-12-24

### Added
- Pinch or double tap a full-screen photo to zoom in, and drag to look around it.

## [2.11.0] - 2026-12-24

### Added
- Tapping a reference photo opens it full screen.

### Changed
- Today's sketch fits the screen without scrolling, and the photos keep their size as you swipe.
  With very large text the page still scrolls, so nothing is out of reach.
- *See how* is a question mark in the corner of the step.

### Removed
- *Hide and draw from memory*, under the reference photos.

## [2.10.0] - 2026-12-24

### Added
- *Refetch* finds three other reference photos.

### Changed
- Reference photos open by themselves on the home screen, so the subject is sent to Openverse
  without a tap.

## [2.9.1] - 2026-12-24

### Fixed
- *Show ref* finds photos of the subject itself. "A bottle" used to bring up a bottling house.

## [2.9.0] - 2026-12-23

### Added
- A running session can be renamed on its plan page.
- The running session is at the top of Journey from the start, before its first sketch.

### Changed
- The plan opens from the pencil beside the running session in Journey, not from the home screen.
  Ending a session early moves with it.
- New icons on the home screen: shuffle arrows for a random sketch and a seedling for Journey.

## [2.8.0] - 2026-12-23

### Added
- A switch in Settings, under the calendar, to turn off the app's own reminders while a session is
  running, so each time reminds you once.
- An *Open Sketch Seed* link in the calendar event.

### Changed
- Settings is a short list of rows in groups. Each says how it is set and opens a page of its own.
- Calendars are grouped by account, with their colours.

## [2.7.0] - 2026-12-23

### Added
- Sessions in your calendar. Pick one in Settings and the running session appears in it as one
  daily event, with your reminder times as its notifications.

## [2.6.1] - 2026-12-23

### Removed
- The line under the goal box about sending it to OpenAI. Settings still says what is sent and when.

## [2.6.0] - 2026-12-23

### Changed
- The plan is a page of its own, behind the pencil at the top. Ending a session early is there
  too, and both can be reached after the day's sketch is done.
- *Click and finish* and *Finish without photo* share a line. *Show ref* sits beside Pinterest
  and Google, whether or not the photos have been seen.

### Removed
- The two-minute timer and the *welcome back* line.
- The introduction above the form for a new session, and its random sketch button. The dice at
  the top does the same.

## [2.5.0] - 2026-12-23

### Changed
- Starting a session is one box: type what you want to learn or draw. AI writes the whole
  plan, including what to draw. This needs your own OpenAI API key; a random sketch does not.
- Plans come from OpenAI's GPT-6.1 Terra instead of Claude, for about half a cent each. An
  Anthropic key saved in 2.4.0 is no longer used.

### Added
- *Try again* on a plan asks for a different one, and *Try again with Sol* asks a stronger model.

### Removed
- The ready-made goals.

## [2.4.0] - 2026-12-23

### Added
- Sessions have a goal and a plan. Pick what to get better at, look the steps over, change any
  of them, and start. The last sketch draws the first one again, side by side.
- A random sketch, from the dice at the top or the home screen, that leaves the session alone.
  It is saved only with a photo, under *Random sketches* in Journey.
- Your own list of things to draw, which come up more often. It is part of the backup.
- Forty subjects to find around you, such as *a shoe by your door*.
- *See how* beside each step.
- Optional: describe a goal in your own words and have Claude plan it, with your own Anthropic
  API key.

### Changed
- A session counts sketches instead of days, so a day off never skips a step. One that is
  already running keeps to its days until it ends.
- **Pinterest** and **Google** are buttons of their own again.

## [2.3.0] - 2026-12-23

### Added
- A reminder to start a session when none is running: once a day, at the first reminder time
  of the last session, or 6pm if there has never been one. It stays quiet on a day already
  drawn, and if the last session had no reminders.

## [2.2.1] - 2026-12-23

### Changed
- Each sketch in *Also drawn that day* has **Replace photo** and **Remove photo** under it,
  like the day's own, instead of a delete icon.
- One without a photo offers **Add a photo** and **Remove sketch**. Removing the photo of one
  with no title removes the whole entry.

## [2.2.0] - 2026-12-23

### Added
- Swipe sideways on a sketch to see the one before or after, in Journey's order.

### Changed
- *Add another sketch* shows only for today and the last two days. Older sketches show the
  extras drawn that day, or nothing.

### Removed
- **Watch first**, from starting a session and from Today. Saved videos stay in Tutorials.
- Reminders in Settings. Times are picked when a session starts and stay until it ends.

## [2.1.0] - 2026-12-23

### Added
- A title for each session, given at the start or later from Journey. Left blank, it is
  *Session 3*.
- 0 to 10 reminder times for each session.
- Journey is grouped by session. Sketches from before sessions existed sit under *100 days of
  sketching*.
- Each sketch shows its session, and when its photo was taken if the photo says so. Photos
  added before this version have no such date.

### Changed
- Rounds are now called sessions.
- Input boxes have rounder corners.

### Removed
- **I'll draw right after…**, which only changed the wording of the notification.

### Fixed
- The app could cancel a reminder at the moment it was due.

## [2.0.1] - 2026-12-22

### Changed
- Starting a round asks one thing: how long. The rest moved under **More options**.
- Pinterest and Google are one tap from the prompt again, beside *See photos*.

## [2.0.0] - 2026-12-22

### Added
- Rounds of 7, 21 or 30 days, or any number up to a year. A missed day just passes.
- Random prompts, with three shuffles a day.
- A small exercise with each prompt, for lines, shapes, proportion, shading or a mix.
- **Just two minutes**, a short timer for when starting is the hard part.
- Reference photos inside the app, from Openverse, with credits.
- Every tenth sketch brings back an old one, then shows both side by side.
- Tutorials: share a video or playlist from YouTube to keep it. Eleven are included.

### Changed
- One reminder a day instead of three.

### Removed
- The fixed hundred days, the streak, the padlocks and the catch-up list.

## Earlier

Versions 1.0 to 1.3.1 are described on the [releases page].

[2.12.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.12.0
[2.11.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.11.0
[2.10.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.10.0
[2.9.1]: https://github.com/shivam1410/sketchseed/releases/tag/v2.9.1
[2.9.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.9.0
[2.8.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.8.0
[2.7.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.7.0
[2.6.1]: https://github.com/shivam1410/sketchseed/releases/tag/v2.6.1
[2.6.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.6.0
[2.5.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.5.0
[2.4.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.4.0
[2.3.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.3.0
[2.2.1]: https://github.com/shivam1410/sketchseed/releases/tag/v2.2.1
[2.2.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.2.0
[2.1.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.1.0
[2.0.1]: https://github.com/shivam1410/sketchseed/releases/tag/v2.0.1
[2.0.0]: https://github.com/shivam1410/sketchseed/releases/tag/v2.0.0
[releases page]: https://github.com/shivam1410/sketchseed/releases
