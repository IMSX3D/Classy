<p align="center"><img src="logo.png" width="72" alt="Classy icon"></p>

<h1 align="center">Classy</h1>
<p align="center"><strong>Your next class and your whole week, at a glance.</strong></p>
<p align="center">An open-source Android timetable · Free · Offline · Ad-free</p>

<p align="center">
  <a href="https://github.com/IMSX3D/Classy/releases"><strong>Download</strong></a> · <a href="#installing-and-upgrading">Upgrading</a> · <a href="https://github.com/IMSX3D/Classy/issues">Feedback</a> · <a href="../README.md">简体中文</a>
</p>
<p align="center"><small>Using 0.1.x? Keep both apps and <a href="#installing-and-upgrading">import your timetable again</a>. Do not clear the old app’s data.</small></p>

<p align="center">
  <img src="preview/overview-en.png" width="100%" alt="The weekly timetable on a tablet and a calculus class on a phone">
</p>

## Check your timetable without opening Classy

Your next room and start time are on your home screen. Wondering if you can sleep in tomorrow? Put both days side by side.

<p align="center">
  <img src="../app/src/main/res/drawable-en-nodpi/widget_preview_twoday.png" width="460" alt="Two days of classes, starting with Calculus today and English tomorrow">
</p>

- **Class cancelled?** Remove just this session. Next week stays on the timetable.
- **School changed the schedule?** Compare the update with your edits before saving.
- **Long walk across campus?** Set an earlier reminder to give yourself time to get there.

Choose a compact widget, today’s agenda or two days. Open the app to see the full week. Notification permissions and battery settings can affect reminders and daily summaries.

## Bring your timetable with you

**Getting started.** Import from a supported school portal, a file or plain text, or add classes by hand. Check the term start date, teaching weeks and period times in the preview. If someone shares a timetable by QR code, use a compatible scanner to get the text for import.

Classy supports academic systems including Zhengfang, Qiangzhi, Qingguo, Chaoxing and Wisedu. School portals, sign-in methods and verification steps change. Check the in-app school list and verify your import.

**Changing phones.** Export your timetable and period times before you switch. Check the in-app guide to find out which formats you can import or export, including Classy, ICS, CSV, WakeUp text and JSON, and HTML.

Your timetable stays on your device and works offline. School sign-in and course parsing happen on your device without routing your courses through a Classy server. School imports, holiday data and update checks use the network.

## Installing and upgrading

For Android 8.0 and later on phones and tablets. Available in English and Simplified Chinese.

> **Keep 0.1.x and its data. You can install the new app alongside it.**
>
> The original signing key was lost. Starting with 0.2.0-preview.3, all official releases use a new signing key and package name (`com.imsx3d.classy.app`). Installing a newer release from 0.1.x adds a separate app. Do not uninstall the old app or clear its data. Version 0.1.1 has no backup feature.
>
> Look for the new obsidian black icon and check the version in **Me → About**. The new app starts with default settings. Import your timetable again, check manual changes and notes, set up reminders and add the new widgets. Turn off reminders in the old app once the new ones work. Future updates to the new app keep your timetable and settings.

Check the [release list](https://github.com/IMSX3D/Classy/releases) for pre-release labels, known issues and downloads. Download `app-arm64-v8a-release.apk` for most phones and tablets, `app-armeabi-v7a-release.apk` for 32-bit ARM devices, or `app-x86_64-release.apk` for x86_64 devices. Verify the download against `SHA256SUMS.txt` from the same release. Later releases with the same package name and signing key support in-place updates. Export a backup first.

In **Me → About → Update channel**, Stable offers newer stable releases only. Preview also offers newer previews. The first version you open sets the default channel. Your choice survives upgrades. Switching channels never downgrades the app or turns on automatic checks. Download the matching `app-<abi>-release.apk` file.

## Help improve Classy

Join QQ group **1108507659** or open a [GitHub issue](https://github.com/IMSX3D/Classy/issues). Never post diagnostic packages or private attachments in public.

If a class shows up in the wrong slot, tell us which week and period you expected and what Classy showed instead. We’d also like to hear about anything that took more taps than it should.

Before [sending feedback](https://github.com/IMSX3D/Classy/issues), hide names, student IDs, account details and personal information in courses and notifications. Never share passwords, verification codes, cookies or tokens. Follow our [security policy](../SECURITY.md) to report security issues privately.

## Build from source

Use JDK 17 or later, Android SDK Platform 37.0 and the project's Gradle Wrapper. Configure the SDK path for your machine, then run these commands from the project root.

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
