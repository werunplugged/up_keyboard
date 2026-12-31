# UP Keyboard

UP Keyboard is a privacy-focused fork of [HeliBoard](https://github.com/Helium314/HeliBoard), specifically developed for Unplugged devices. Built on HeliBoard's solid foundation (which itself is based on AOSP / OpenBoard), UP Keyboard extends the feature set with advanced offline voice recognition capabilities and thoughtful improvements tailored for the Unplugged ecosystem.

Like its predecessor, UP Keyboard does not use internet permission and operates 100% offline, ensuring your privacy is never compromised.

## Table of Contents

- [Key Features (Unplugged Additions)](#key-features-unplugged-additions)
- [Core Features (Inherited from HeliBoard)](#core-features-inherited-from-heliboard)
- [Building and Versions](#building-and-versions)
- [Contributing](#contributing-)
   * [Reporting Issues](#reporting-issues)
   * [To Community Creation](#to-community)
   * [Code Contribution](CONTRIBUTING.md)
- [License](#license)
- [Credits](#credits)

# Key Features (Unplugged Additions)

UP Keyboard builds upon HeliBoard with the following major enhancements:

## Built-in Offline Voice Recognition
- **Local Speech-to-Text**: Integrated Whisper/GGML engine for completely offline voice recognition
- **No Cloud Dependencies**: All voice processing happens on-device, ensuring complete privacy
- **System-wide Service**: Acts as a system voice recognition service, allowing other apps to leverage UP Keyboard's voice input capabilities
- **Visual Feedback**: Custom voice input UI with waveform visualizer, countdown timer, and clear status indicators

## Advanced Voice Features
- **Voice Activity Detection (VAD)**: Intelligent detection of speech start/end for improved voice input experience
- **Multilingual Recognition**: Support for multiple languages with automatic language detection
- **Configurable Voice Settings**: Fine-tune voice input behavior to match your preferences

## Flexible Language Settings
- **Dual Settings Modes**: Choose between using system languages or manual language selection
- **Language Detection**: Improved language detection and handling for multilingual typing

## Enhanced Layouts
- **iOS-style Keyboard Layouts**: Optional iOS-style functional and symbol keyboard layouts with prominent emoji and language switch keys

# Core Features (Inherited from HeliBoard)
<ul>
  <li>Add dictionaries for suggestions and spell check</li>
  <ul>
    <li>build your own, or get them  <a href="https://codeberg.org/Helium314/aosp-dictionaries#dictionaries">here</a>, or in the <a href="https://codeberg.org/Helium314/aosp-dictionaries#experimental-dictionaries">experimental</a> section (quality may vary)</li>
    <li>additional dictionaries for emojis or scientific symbols can be used to provide suggestions (similar to "emoji search")</li>
    <li>note that for Korean layouts, suggestions only work using <a href="https://github.com/openboard-team/openboard/commit/83fca9533c03b9fecc009fc632577226bbd6301f">this dictionary</a>, the tools in the dictionary repository are not able to create working dictionaries</li>
  </ul>
  <li>Customize keyboard themes (style, colors and background image)</li>
  <ul>
    <li>can follow the system's day/night setting on Android 10+ (and on some versions of Android 9)</li>
    <li>can follow dynamic colors for Android 12+</li>
  </ul>
  <li>Customize keyboard <a href="layouts.md">layouts</a> (only available when disabling <i>use system languages</i>)</li>
  <li>Customize special layouts, like symbols, number,  or functional key layout</li>
  <li>Multilingual typing</li>
  <li>Glide typing (<i>only with closed source library</i> ☹️)</li>
  <ul>
    <li>library not included in the app, as there is no compatible open source library available</li>
    <li>can be extracted from GApps packages ("<i>swypelibs</i>"), or downloaded <a href="https://github.com/erkserkserks/openboard/tree/46fdf2b550035ca69299ce312fa158e7ade36967/app/src/main/jniLibs">here</a> (click on the file and then "raw" or the tiny download button)</li>
  </ul>
  <li>Clipboard history</li>
  <li>One-handed mode</li>
  <li>Split keyboard</li>
  <li>Number pad</li>
  <li>Backup and restore your settings and learned word / history data</li>
</ul>

# Building and Versions

To build locally you need JDK 21, Android SDK 36, NDK 28.0.13004108 and [Git LFS](https://git-lfs.com) (the voice models are LFS files, run `git lfs pull` if they are missing):

```
./gradlew :app:assembleDebug
```

Add `-PincludeMultilingualVoice=true` to include the large multilingual voice model. Without it, voice input works in English only.

## Versions
Versions are `17.<minor>.<patch>` (major version 17 in all Unplugged apps):

- Development happens on a version branch `v17.<odd minor>.0`, e.g. `v17.1.0`, opened from `main`. Feature branches (`UNP-<ticket>-<title>`) open from it, and their pull requests go back into it, not into `main`. The patch is the number of the Jenkins build, so it can skip numbers.
- A release is the version branch merged into `main` with the next even minor, e.g. `v17.1.0` is released as `17.2.0`. Set `versionName` in `app/build.gradle.kts` before the merge.
- The `versionCode` of every Jenkins build is a time in epoch seconds, set by Jenkins and never by hand, so an older build can't be released over a newer one. The `versionCode` in `app/build.gradle.kts` is only for local builds.
- After merging a new HeliBoard version, raise `UPSTREAM_VERSION_CODE` in `AppUpgrade.kt` to HeliBoard's `versionCode`. Otherwise its settings upgrades don't run.

## Jenkins
The build is defined in `Jenkinsfile` and `Dockerfile`. The Jenkins job itself still has to be created. Until then every build, including a release build, gets the `versionName` and `versionCode` from `app/build.gradle.kts` as they are.

- `main` and version branches build automatically on every push and are published to JFrog. This includes every merge into a version branch.
- `UNP-<ticket>-<title>` branches are built by hand: open the branch in Jenkins and use **Build with Parameters**. These builds are not published.
- The release is signed with the Unplugged app key, not with the platform key.
- Keep the SDK, build tools and NDK versions in the `Dockerfile` in sync with `app/build.gradle.kts`.

This repository is public, so passwords, tokens and server addresses (JFrog, Vault) must never be in these files. They come from Jenkins.

Setting up the job:
- Set `VAULT_ADDR` in the properties of the Jenkins folder.
- Don't build pull requests from forks. They can change the `Jenkinsfile`, and would run with our credentials.
- The shared Android builder has to download Git LFS files. Without the voice models the release build stops in `checkVoiceModel`.

# Contributing ❤

UP Keyboard is a fork of HeliBoard with Unplugged-specific enhancements. We welcome contributions!

## Reporting Issues

Please report bugs and request features through the Unplugged support app.

## To Community
You can share your themes, layouts and dictionaries with other people:
* Themes can be saved and loaded using the menu on top-right in the _adjust colors_ screen
* Custom keyboard layouts are text files whose content you can edit, copy and share
  * this applies to main keyboard layouts and to special layouts adjustable in advanced settings
  * see [layouts.md](layouts.md) for details
* Creating dictionaries is a little more work
  * first you will need a wordlist, as described [here](https://codeberg.org/Helium314/aosp-dictionaries/src/branch/main/wordlists/sample.combined) and in the repository readme
  * the you need to compile the dictionary using [external tools](https://github.com/remi0s/aosp-dictionary-tools)
  * the resulting file (and ideally the wordlist too) can be shared with other users

## Code Contribution
See [Contribution Guidelines](CONTRIBUTING.md)

# License

UP Keyboard (as a fork of HeliBoard, which is itself a fork of OpenBoard) is licensed under GNU General Public License v3.0.

 > Permissions of this strong copyleft license are conditioned on making available complete source code of licensed works and modifications, which include larger works using a licensed work, under the same license. Copyright and license notices must be preserved. Contributors provide an express grant of patent rights.

See repo's [LICENSE](/LICENSE) file.

The app shows the required notices under About → Open-source license. The texts are in `app/src/main/assets/licenses`. When adding a library, model, dictionary, font or other third-party work, add it to `notices.txt` there. Don't remove the credits, the warranty notice or the source code address, the GPL requires them.

Since the app is based on Apache 2.0 licensed AOSP Keyboard, an [Apache 2.0](LICENSE-Apache-2.0) license file is provided.
The icon is licensed under [Creative Commons BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). A [license file](LICENSE-CC-BY-SA-4.0) is also included.

## Third-Party Libraries for Voice Features

The voice recognition and voice activity detection features use the following libraries with their respective licenses:

**Speech Recognition:**
- **OpenAI Whisper Models** - Pre-trained speech recognition model weights (MIT License)
  - Reference: https://github.com/openai/whisper/blob/main/LICENSE
- **FUTO ACFT-Finetuned Whisper Models** - Optimized for mobile with dynamic audio context (Apache-2.0 License)
  - Reference: https://huggingface.co/collections/futo-org/whisper-acft-667c430f8de3a22b73151d74
  - ACFT optimization: https://github.com/futo-org/whisper-acft
- **Whisper.cpp / GGML** - C/C++ implementation for running Whisper models (MIT License)
  - Reference: https://github.com/ggml-org/whisper.cpp

**Voice Activity Detection:**
- **android-vad by Georgiy Konovalov** - Voice activity detection library (MIT License)
  - Reference: https://github.com/gkonovalov/android-vad
- **WebRTC VAD** - Underlying VAD implementation (BSD-style license)

These third-party libraries retain their original licenses and copyrights.

# Credits

## UP Keyboard Specific
- **Unplugged Team** - Voice recognition integration and Unplugged-specific enhancements
- **OpenAI** - [Whisper](https://github.com/openai/whisper) base models and pre-trained weights for speech recognition
- **FUTO** - [ACFT-finetuned Whisper models](https://huggingface.co/collections/futo-org/whisper-acft-667c430f8de3a22b73151d74) optimized for on-device mobile use with dynamic audio context
- [Whisper.cpp](https://github.com/ggerganov/whisper.cpp) - C/C++ port of Whisper for efficient on-device inference
- [GGML](https://github.com/ggerganov/ggml) - Machine learning library for efficient inference
- [android-vad](https://github.com/gkonovalov/android-vad) by Georgiy Konovalov - Voice activity detection library
- [WebRTC](https://webrtc.org/) - Voice activity detection implementation

## HeliBoard and Upstream Projects
- [HeliBoard](https://github.com/Helium314/HeliBoard) - The upstream keyboard project this fork is based on
- Icon by [Fabian OvrWrt](https://github.com/FabianOvrWrt) with contributions from [The Eclectic Dyslexic](https://github.com/the-eclectic-dyslexic)
- [OpenBoard](https://github.com/openboard-team/openboard)
- [AOSP Keyboard](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/)
- [LineageOS](https://review.lineageos.org/admin/repos/LineageOS/android_packages_inputmethods_LatinIME)
- [Simple Keyboard](https://github.com/rkkr/simple-keyboard)
- [Indic Keyboard](https://gitlab.com/indicproject/indic-keyboard)
- [FlorisBoard](https://github.com/florisboard/florisboard/)
- [HeliBoard contributors](https://github.com/Helium314/HeliBoard/graphs/contributors)
