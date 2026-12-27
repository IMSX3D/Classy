<p align="center"><img src="logo.png" width="52" alt="Classy icon"></p>

<h1 align="center">Classy</h1>
<p align="center">
  <a href="https://github.com/IMSX3D/Classy/releases"><strong>Download</strong></a> · <a href="#install-and-upgrade">Upgrading</a> · <a href="https://github.com/IMSX3D/Classy/issues">Feedback</a> · <a href="../README.md">简体中文</a>
</p>

<p align="center"><img src="preview/overview-en.png" width="100%" alt="Week 16 on a tablet, with Monday’s 8:00 calculus class in Hall 302 open on a phone"></p>

<h2 align="center">Your week at a glance.<br>Your next class a tap away.</h2>
<p align="center">See where the week fills up and where you’ve got time to spare.<br>Tap a class for the time, the room and who’s teaching.</p>
<p align="center">Free and open source for Android<br>No ads · Works offline</p>

> **Moving from 0.1.x?** Keep the old app and its data. Your timetable and settings won’t transfer automatically. [See how to upgrade](#install-and-upgrade).

## Check your timetable without opening Classy.

<p align="center"><img src="../app/src/main/res/drawable-en-nodpi/widget_preview_today_small.png" width="42%" alt="Next Class, 2 by 1"></p>

**Next Class · 2×1** tells you where to go before class. Once class starts, it tells you when you’re free.

<p align="center"><img src="../app/src/main/res/drawable-en-nodpi/widget_preview_today.png" width="32%" alt="Today, 2 by 2"> <img src="../app/src/main/res/drawable-en-nodpi/widget_preview_twoday.png" width="62%" alt="Today &amp; Tomorrow, 4 by 2"></p>

**Today · 2×2** gets shorter as the day goes on. Tap to bring earlier classes back into view. Stretch the widget to make room for a calendar.

**Today & Tomorrow · 4×2** puts two days side by side. Scroll to the end of tomorrow without moving today’s list.

Long-press an empty spot on your home screen and find Classy under Widgets. Sizes vary by launcher.

## Cancelled this week. On for next week.

When a class is cancelled, tap **Delete this occurrence**. Next week’s class stays right where it is. If your school changes the timetable, compare the new schedule with your edits and choose what to keep.

Back-to-back classes on opposite sides of campus? Set your reminder ten minutes earlier to give yourself time to walk.

## Your timetable goes where you go. Even offline.

Import from your school, a file or plain text. Or add classes by hand. Check the term start date, teaching weeks and class times before saving.

Your timetable stays on your device. Switching phones? Export your timetable and class times. The in-app guide lists the available formats.

School support depends on the portal and sign-in method. School imports, holiday data and update checks need an internet connection. Permissions and battery settings can affect reminders and daily summaries.

## Install and upgrade

Classy supports Android 8.0 and later in English and Simplified Chinese. Choose a stable release or preview on the [releases page](https://github.com/IMSX3D/Classy/releases). Most devices use `app-arm64-v8a-release.apk`. See the release notes for other architectures and checksums.

- **Coming from 0.1.x?** Look for a white C on black. Both apps can stay installed. Keep the old app and its data. Timetables and settings won’t transfer automatically. Import again, check edits and notes, set reminders and add the new widgets. Turn off old reminders only after the new ones work.
- **Updating from Preview 3?** Export your timetable first. You can install the new build over one with the same signature. If Android reports a signature mismatch, stop and keep the existing app and data.

In About, choose Preview to receive both preview and stable releases. Switching back to Stable won’t downgrade the app.

## Help improve Classy

A class out of place? A step that takes one tap too many? [Open an issue](https://github.com/IMSX3D/Classy/issues) or join QQ group **1108507659**. For timetable errors, include the week and period you expected and what appeared instead.

Hide personal details in screenshots. Never post diagnostic packages, private attachments, passwords, verification codes, cookies or tokens. Report security issues privately under our [security policy](../SECURITY.md).

## Build from source

Use JDK 21, Android SDK Platform 37.0 and the project's Gradle Wrapper. Configure the SDK path for your machine, then run these commands from the project root.

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

For local testing, `./gradlew :app:assemblePreview` uses a separate application ID, debug signing and release optimization. Official previews use `assembleRelease` and the release key.

`assembleRelease` checks for the official Classy signing certificate. For local builds, use Debug or Preview. A personal signing key will fail the official certificate check.

## Origins and acknowledgements

Classy began with [Sleepy](https://github.com/lingion/sleepy) by lingion. We thank lingion and all Sleepy contributors for the timetable foundation, academic protocols and parsers. Classy’s maintainers and community now guide its design, roadmap and releases.

Classy includes modifications to Sleepy and is licensed under [GNU GPL v3](../LICENSE). You may use, study and modify it. When distributing copies, retain the required notices, pass on the licence and provide corresponding source as required. Authors retain their rights. Third-party works carry their own terms.

| Source | Contribution |
| --- | --- |
| [YZune](https://github.com/YZune) · WakeUp and [dIT8Zv / WakeupSchedule_BUPT](https://github.com/dIT8Zv/WakeupSchedule_BUPT) | Course model, parsers and school URLs (Apache-2.0) |
| [XingHeYuZhuan / shiguang_warehouse](https://github.com/ShiGuangSchedule/shiguang_warehouse) | WHUT period mapping (MIT) and protocol references |
| Nevodev (Nevoit) · [Cresto](https://github.com/Nevodev/Cresto) and [Pear Wall](https://github.com/Nevodev/Pear-Wall) | Glasense components and tone curve (Apache-2.0), lighting reference |
| Kyant0 · [shapes](https://github.com/kyant0/shapes) and [backdrop](https://github.com/Kyant0/AndroidLiquidGlass) | Shape and backdrop libraries (Apache-2.0), refraction reference |
| [Google / Material Color Utilities](../app/src/main/java/com/imsx3d/classy/util/hct/README.md) | HCT colour calculations (Apache-2.0) |
| [chen08209 / FlClash](https://github.com/concord-net/FlClash) | Geometry, motion and snapping references |

Thank you to everyone who contributed code, tested imports or documented school systems. Find the credits and offline texts under **About → Open source licences and credits**.

[Sources and changes](../app/src/main/assets/notices/sources.txt) · [Parser inventory](../app/src/main/assets/PARSERS_NOTICE.json) · [Runtime dependencies](../app/src/main/assets/notices/runtime.txt) · [Notices](../app/src/main/assets/notices)

[Contribute](../CONTRIBUTING.md) · [Code of conduct](../CODE_OF_CONDUCT.md) · [Licence](../LICENSE)
