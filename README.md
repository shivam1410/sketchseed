# Sketch Seed

A small drawing habit app for Android. Say what you want to learn, get one thing to draw at
a time, photograph it, done.

The app never asks *"what do you want to draw today?"* — deciding is the part that
kills the habit. It says *"here's today's sketch"* and gets out of the way.

<p align="center">
  <img src="docs/screenshots/01-today.png" width="30%" alt="Today: the session, which sketch this is, one subject, the step to practise, and the buttons to finish">
  <img src="docs/screenshots/02-journey.png" width="30%" alt="Journey: how many sketches and sessions so far, over everything drawn, grouped by session">
  <img src="docs/screenshots/03-round.png" width="30%" alt="Choosing a session: a box for what you want to learn or draw, how many sketches, and reminder times">
</p>
<p align="center">
  <em>Today · Journey · Choosing a session</em>
</p>

## How it works

It used to be a hundred days in a fixed order, with a streak. That design has a flaw: miss
a week and the app greets you with a number of days to catch up on, which is a good reason
not to open it. So the hundred days, the streak, the padlocks and the catch-up list are gone.

**A session is a goal and a few small steps.** Type what you want to learn or draw, and for how
many sketches: 7, 21, 30 or any number up to a year's worth. AI plans it. You see the whole
plan before you start, and can change any of it then or later. One session runs at a time.

**It counts sketches, not days.** A day off changes nothing: the next sketch is still the next
step. Nothing piles up and nothing mentions it. Sessions begun before 2.4 keep to the calendar until they end.

**Or draw something for no reason.** The shuffle arrows at the top give you one random subject. Nothing
is saved unless you add a photo, and your session stays on the step it was on.

**The only number goes up.** *Sketch 21* is your twenty-first sketch, whenever you drew it.
Sketches from before sessions existed are kept and counted, under *100 days of sketching*.

### The plan

AI writes all of it from what you typed: the title, the steps, and what to draw. A week is
usually a few steps held for two sketches each, then the first subject again, shown side by side
with your first try. Longer sessions come in themes of about a week. Things you name join your own
list, and things you don't want are left out.

Look it over, edit a step, take a subject off, or say what to change. It is asked once a session
and not every day. See [Planning with AI](#planning-with-ai).

The question mark beside a step looks up what it means for someone who has never done it.

### Today's subject

The current step, and one of the subjects from the plan that you haven't drawn yet.

A random sketch has no plan, so the app picks: things around you (*a shoe by your door*), your own
list, which comes up more often than its size, and the hundred objects in the pack. It leaves out
what you drew lately, and anything rated hard until you have 30 sketches.

If it bores you, shuffle: three times a day, which is enough to dodge a dull one and too few
to spend the evening choosing.

The subject is worked out from the session, the date and the shuffles used, never stored. The
reminder and the screen arrive at the same answer without either writing anything down.

### The day starts at 6am, not midnight

Someone still awake at half past midnight thinking *"I should draw today's"* is, by any
human account, finishing yesterday. So a drawing day runs 6am to 6am. Only the sketches use
this clock; the reminder reads the wall clock, because a 6pm nudge means 6pm.

Records store the wall-clock time they were finished at, but the day a sketch counts for is
decided once, when it's written, and never re-derived.

## What's in it

- **Today** — the subject, the step, reference photos, and *Click and finish*. When no session is running, this is where you plan one.
- **Random sketch** — one subject outside any session, and your list of things to draw.
- **Journey** — everything you have drawn, newest first, under the session it was drawn in.
  The pencil beside the running session opens its plan, to rename it, change what is left or end it
  early. Past sessions can be renamed. Random sketches have a group of their own.
- **Sketch detail** — one sketch, its session, when and how you drew it, when the photo was taken
  if the photo says so, and anything extra from that day. Swipe sideways for the one before or after.
- **Tutorials** — YouTube videos and playlists you saved, and a few to start with.
- **Settings** — the calendar for sessions and your OpenAI key, then Drive backup, export and import, and delete, then the update check. Each row says how it is set and opens a page of its own.

## Reference photos

Today's subject opens with three photos from [Openverse](https://openverse.org), a catalogue of
openly licensed images, with the title, author and licence under each. *Refetch* finds three
others, and tapping one opens it full screen, where it can be zoomed. A random sketch only fetches them when you tap *Show ref*.

Nearly all are photographs, which suits the practice: looking at the thing and not copying
someone else's lines. The search is not limited to images labelled as photographs, because most
photos carry no label and the best matches would be missed. Only the subject is sent, with no key and no account.
Openverse allows each internet connection a limited number of searches a day; past that, photos fail until the next day.
Pinterest and Google Images are one tap away, right beside it.

For an open subject such as *something with a lid*, tap what you found first: a jar, a teapot.

## Planning with AI

Starting a session needs your own OpenAI API key, pasted in Settings. Each plan or change is
one request to OpenAI, paid for by your account: about half a cent for a week's plan. It carries your goal, the
plan so far, what you ask to change, your list of things to draw and the names of the bundled
subjects. No sketches, no history. It goes out only when you tap the button.

The key is encrypted with a key held by the Android Keystore, is never logged, and is not part of
any backup, so a new phone needs it again. GPT-6.1 Terra writes the plan. *Try again*
asks it for a different one, and *Try again with Sol* asks GPT-6.2 Sol, which costs about twice as
much. Both are named in `PlanModel`.

## Saving tutorials from YouTube

In YouTube, tap **Share** and pick Sketch Seed. A toast confirms it and you are still in
YouTube, because being thrown into another app is a poor reward for saving something. A
video saves as a video and a playlist as a playlist; a link to a video *inside* a playlist
asks which you meant. **Add a link** on the Tutorials screen does the same for a pasted one.

A playlist is one card that opens in YouTube. Listing its videos here would need an API
key, and mixes YouTube generates for you have no list to come back to, so sharing from one
saves just the video.

**Only the ID is kept, never the address.** Any app can share text at this one and a backup
can be edited by hand, so every link opened and every picture loaded is rebuilt from an ID
that has been checked, rather than from whatever arrived.

Saving never waits for the network. The title comes from YouTube's public oEmbed endpoint
afterwards; share something offline and it is named the next time you open the screen.

Eleven hand-picked tutorials come with the app, in `assets/tutorials.json`.

## Capturing a sketch

Camera or gallery, chosen per sketch. Photography is delegated to whatever camera app
you already have via `ACTION_IMAGE_CAPTURE`, and the gallery route uses the system
photo picker.

Neither needs a permission — and the camera one specifically **because the app
declares no `CAMERA` permission**. The platform only starts requiring it for this
intent once an app declares it, so not declaring it is what keeps the flow
permission-free. The camera writes into a cache directory exposed through a
`FileProvider`; `PhotoStore` then downscales it into place and the temp file is
disposable.

An earlier version used the ML Kit document scanner for its auto-crop and de-skew.
That is gone: it framed sketching as document scanning, and it needed Play Services.

**No AI.** An earlier version generated a one-line drawing tip with Gemini Nano, on
the device. It is gone. It was a garnish on a screen whose entire premise is having
nothing to decide, it was absent on most hardware, and keeping it meant carrying a beta
dependency and a model-download state machine to sometimes say something a beginner's
book says better. Prompts, exercises and tutorials are all picked by hand.

## Backup

A zip of the journey and every sketch, kept in a hidden folder in your own Google
Drive, uploaded shortly after you finish a day.

Android Auto Backup is deliberately **off** (`allowBackup="false"`). It looked like the
cheaper option — no account, no code — but it caps at 25 MB and silently drops
everything past it, it resets whenever the signing key changes, and the user can
neither trigger it nor see whether it worked.

Backed up: every sketch with its photo, prompt, exercise and date, the extras, your sessions,
your saved tutorials and your list of things to draw. Your OpenAI key is not in it. Automatic backups start once you have drawn something. Older
backups still restore; one from before tutorials existed leaves those on this phone alone.

Two things make it recoverable rather than merely present:

1. **One generation is kept.** A new backup renames the current one to
   `sketchseed-backup-previous.zip` before uploading. A backup that only ever holds
   the newest state is only as trustworthy as the state that produced it — anything
   that empties the journey locally would, one automatic run later, empty the backup.
2. **Restore replaces, and adopts before it deletes.** Merging two journeys would
   produce a state nobody could explain, so restore
   overwrites wholesale behind a confirmation. New sketches are copied into place
   before any old ones are removed, so an interruption leaves you with both copies
   rather than neither.

The Drive copy is hidden in `appDataFolder`, which means you cannot open or move it
yourself. **Export a copy** in Settings writes the identical zip to ordinary storage —
no account, no Drive scope, restorable into any build.

> **Signing and Drive are linked.** Authorization is granted to an OAuth client bound
> to the applicationId *and* the signing certificate. Re-sign the app with a different
> key and every Drive call fails until that certificate's SHA-1 is registered in the
> Google Cloud project. This is why the release build is signed with the debug
> certificate — see [Building](#building).

## Reminders

Each session has its own, from none to ten a day. You pick the times when you start it.
A new session starts with the last one's times; the first gets a single one at 6pm.

**Nothing arrives once you have drawn.** That is decided when the reminder fires, not by
cancelling anything when you finish, so it holds however the day played out.

**With no session running, it suggests starting one.** Once a day, at the first of the last
session's times, or 6pm if there has never been one. The day after a session runs out it says
that instead. If the last session had no reminders, this stays quiet too.

WorkManager rather than exact alarms. A drawing reminder is fine arriving a few minutes
late, and this survives reboots and Doze without the exact-alarm permission Android now
guards closely. Denying the notification permission costs only the reminders.

**A nudge more than two hours from its time is dropped.** Inexactness is the price of
not using exact alarms, but Doze, battery saver or an app upgrade can hold a job for
much longer — and a held job runs at the next opportunity, which is usually the moment
you open the app. Without a check on how late it is, opening the app hands you a
reminder for a time long gone. Saying nothing is better than saying the wrong thing.

Reminder delays are elapsed durations, so moving timezone leaves a pending one counted
out at the old offset. A receiver on `TIMEZONE_CHANGED` and `TIME_SET` re-anchors them —
neither needs a permission. Not `BOOT_COMPLETED`, which does: WorkManager restores its
own jobs across a reboot. A DST rollover inside one zone broadcasts neither, so that
still lags until the next launch.

The reminder is re-enqueued rather than updated in place. WorkManager fires periodic work
at `last_enqueue_time + initialDelay`, and updating preserves the original
`last_enqueue_time` — so a correctly computed delay was being measured from whenever the
reminder was first created, and it fired early by exactly that gap. Hours, on an
install of any age. Re-enqueueing resets the anchor, which is the only thing that makes
the time you picked the time you get.

## In your calendar

Pick a calendar in Settings, where they are grouped by account, and the running session appears in it as **one daily event**, with the
reminder times as its notifications. It is off until you do, and that is when Android asks for the
calendar permission.

**It starts at the last reminder time.** A calendar notifies some minutes *before* an event, never
after it, so an event at 9am could not notify at 6pm. One at 6pm can notify at 9am. Google's
calendars take five notifications an event, so with more times than that the last five are used. A
session with no reminders has no event.

**It links back.** The event's description has an *Open Sketch Seed* link.

**It shows only what is left.** Finish a sketch and the event moves to tomorrow, taking the rest of
today's notifications with it. Miss a day and it moves along instead of leaving a gap behind.
Finish or end the session, or choose *Don't use a calendar*, and it is removed. Change or delete it in the calendar
app and the next sketch puts it back.

The app's own reminders, which know what today's subject is, still come as well. A switch under the
calendar turns them off while a session is running. The app still speaks up when a session is over
or none is running, since the calendar has nothing to say then, and it takes over again if the
event is ever missing. It cannot tell whether the calendar app really notifies, so check that first:
Google Calendar stayed silent for a calendar that was only on the phone when this was tested.

## Finding out there is a new version

This app is sideloaded, not installed from Play, so nothing tells you a new build
exists. Every release so far relied on you going and looking, which means the restore
fix in 1.2.2 — the one that stops a hand-edited backup deleting your sketches — only
reached people who happened to check.

**Settings asks GitHub, and nothing else does.** Opening Settings triggers one
unauthenticated GET against the public releases feed, at most twice a day; tapping the
row asks immediately. Nothing about you or the phone is sent, there is no account, and
no other screen mentions updates. The Today screen is the one place the app has to stay
out of the way, and a version number is not a reason to draw.

Twice a day rather than every visit because the check rides on a screen you can open
repeatedly in a minute, and the feed allows sixty calls an hour per address before it
starts refusing. The timestamp is written even when a check *fails*, since a refusal is
exactly when a retry loop would do the most damage.

**A version it cannot read is not an update.** Tags are typed by hand, and this project
has published both `v1.1` and `v1.1.1`, so the comparison pads the shorter side with
zeros and compares components as numbers — `1.10` is after `1.9`, which sorting text
gets backwards. A tag that will not parse, a draft, a pre-release, or a release with no
APK attached all resolve to "say nothing". Offering to replace a working app is a claim
worth being sure of.

### Downloading and installing it

Three separate things stand between a published APK and a replaced app, and only one of
them is this app's own work:

1. **Where it came from.** An asset URL that is not on a GitHub host is refused, so the
   address being fetched is never simply whatever a field in the reply said.
2. **What arrived.** The bytes are checked against the SHA-256 GitHub publishes before
   anything is handed on. A truncated or altered download is thrown away rather than
   shown to you as something to approve. Nothing to compare against is treated as a
   failed check, not a passed one — that inversion is how verification becomes decor.
3. **What it may replace.** Android refuses to install an APK signed with a different
   certificate over an installed app. That is the real guarantee, it belongs to the
   platform rather than to this code, and nothing here can weaken it.

The install itself is always yours. The app opens the system installer and Android asks;
it cannot install anything silently, and `REQUEST_INSTALL_PACKAGES` only buys the right
to *ask*. That permission is granted by you in system settings and never by a dialog, so
the app checks at the moment you tap Install and sends you there if it is missing —
asking earlier would be a question with no context attached.

**Play Protect gets a say too, and it is worth expecting.** On a phone signed in to a
Google account, confirming the install is usually followed by *"App scan recommended —
Play Protect hasn't seen this app before"*. That is Google reacting to a sideloaded APK
with few installs, not to anything about this one, and it appears however the APK
arrived. Either choice gets you there: **Scan app** sends it to Google and continues, or
**More details → Install without scanning** skips it. Nothing in the app can pre-empt
this, and nothing should — it is the platform telling you it does not recognise what you
are installing, which is exactly true.

The download lands in the cache directory, which is cleared at the start of every
attempt: there is no resume story here, and a cache quietly filling with old APKs is the
kind of failure nobody notices. It is written under a temporary name and renamed only
once verified, so an interrupted transfer can never be mistaken for a finished file.

## Extra sketches

Some prompts take a minute. A finished day can hold any number of **extra sketches**,
each with a title and an optional photo, from the home screen, or from
the sketch itself for two days after. Older days show their extras and nothing to add. Each photo can be replaced or removed, like the day's own.

They never add to the count, so one a day keeps meaning one a day.

## Tech

Single-module Kotlin app.

- Jetpack Compose + Material 3, dynamic colour where the device offers it
- DataStore + kotlinx.serialization for persistence — one small record a day stays
  tiny for years, so it is one JSON blob rather than a database. No Room, no schema
  migrations, no annotation processor.
- Coil 3 for image loading
- No authentication, no backend, no analytics. The only servers the app ever talks to
  are your own Google Drive, GitHub's public releases feed when Settings is open,
  YouTube for the titles and pictures of tutorials, Openverse when you ask for photos, and
  OpenAI if you add a key and ask for a plan.

| | |
|---|---|
| minSdk | 26 (`java.time` without desugaring, per-app install permission) |
| compileSdk / targetSdk | 36 |
| AGP / Gradle / JDK | 8.13.2 / 8.14.3 / 17 |

### Layout

```
domain/     pure Kotlin — sessions, plans, the day's subject, models (unit tested)
data/       DataStore repositories, prompt pack loading, photo storage
backup/     Drive client, archive format, restore
calendar/   the session as an event in a phone calendar
notify/     the daily reminders and their timing
planner/    plans from OpenAI, and the key they need
references/ Openverse search and photo credits
tutorials/  YouTube links, their titles, and the bundled ones
update/     release check, version comparison, APK verification (unit tested)
ui/         Compose screens, one package per screen
```

`domain/` has no Android dependencies, which is why the rules that matter — when a
session ends, what comes up next, and when an old sketch returns — are covered by fast JVM tests. The same
applies to the parts of `update/` that decide anything: version comparison, reading the
releases feed, the check interval, and the digest check are all plain Kotlin, and the
feed parser is pinned against a reply GitHub really sent so an upstream rename shows up
as a failing test rather than as a check that silently never finds anything.

## Building

```bash
./gradlew assembleDebug
```

```bash
./gradlew testDebugUnitTest
```

Photo storage is covered by instrumented tests, because the bug they guard against
lived in `BitmapFactory`'s bounds-decoding contract, which JVM stubs don't reproduce.
These need a connected device or emulator:

> **Use an emulator, not the phone you draw with.** Some of these tests clear the app's
> own storage, sketches included.

```bash
./gradlew connectedDebugAndroidTest
```

Or open the project in Android Studio and run it.

### A shareable APK

```bash
./gradlew assembleRelease
```

Produces a minified ~2.5 MB APK at `app/build/outputs/apk/release/app-release.apk`,
installable by anyone who sideloads it.

It is signed with the **debug** certificate on purpose. Drive authorization is bound to
the applicationId plus a signing certificate, and the debug one is what is registered;
signing with a fresh release key authorises fine and then fails every Drive call. To
move to a real release key, generate a keystore, register its SHA-1 in the Google Cloud
project alongside the existing one, then point `signingConfigs` at it. Play will not
accept a debug-signed APK, so that step is required before publishing.

## The prompts

A hundred short subjects, from `Apple` to `Self Portrait`, and forty things to find around you,
in `app/src/main/assets/prompts.json`. `search` is what to look up when the text itself would
find nothing useful, `flat` keeps a subject away from steps about form and light, and `examples`
are what an open one might turn out to be. Hard ones are held back.

Editing them will not rewrite your history: each finished sketch keeps the prompt and the
exercise it was drawn from. The `twists_…` arrays in `strings.xml` are the
exercises of sessions begun before plans.
