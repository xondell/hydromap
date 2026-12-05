<div align="center">

# 🌊 Hydromap

### Native Android geo-tracker for public drinking-water sources

Hydromap finds nearby drinking fountains and water points using **OpenStreetMap / Overpass data**, with a radar-inspired interface, local caching and contribution-oriented features.

![Kotlin](https://img.shields.io/badge/Kotlin-native-B125EA?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-UI-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-API_24+-3DDC84?logo=android&logoColor=white)
![Room](https://img.shields.io/badge/Room-offline_cache-3DDC84)
![OpenStreetMap](https://img.shields.io/badge/OpenStreetMap-Overpass-7EBC6F?logo=openstreetmap&logoColor=white)

</div>

---

## Mission

Public drinking water is useful only if people can quickly discover it and understand the available metadata.

Hydromap turns nearby water infrastructure into an interactive mobile map with a simple loop:

```text
Discover → Inspect → Filter → Navigate → Contribute → Cache
```

## Features

- 📡 radar-style geographic interface
- 🌍 OpenStreetMap / Overpass source discovery
- 🎚 adjustable search radius
- 💧 source details such as potable status, cost, refill capability and accessibility
- ♿ quick filtering for potable / accessible locations
- 📷 photo attachment flow for contributed sources
- 🧭 hand-off to Google Maps for navigation
- 🏅 XP / contribution gamification
- 🗄 Room-backed local cache for selected regional data

## Tech stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose |
| Local persistence | Room |
| Geographic data | OpenStreetMap / Overpass API |
| Navigation | Google Maps hand-off |
| Build | Gradle Kotlin DSL |

## Build & run

### Requirements

- Android Studio
- Android SDK / emulator or physical device
- Android API 24+ compatible target/device

```bash
git clone https://github.com/xondell/hydromap.git
cd hydromap
cp .env.example .env
```

Open the repository in Android Studio, let Gradle sync and run the app.

The repository contains a `GEMINI_API_KEY` environment placeholder for AI-related configuration where used by the project. Never commit a real key.

## Repository structure

```text
hydromap/
├── app/                    # Android application module
├── gradle/                 # Gradle wrapper/config
├── .env.example            # Local secret/config template
├── build.gradle.kts
├── gradle.properties
└── settings.gradle.kts
```

## Data note

OpenStreetMap data is community-maintained. Potability, accessibility and other tags should be treated as source metadata rather than as a guarantee of current real-world conditions.

## Project status

Hydromap is a product/prototype repository exploring how geospatial data, offline mobile UX and community contribution can work together in a focused utility.

## Build configuration notes

The Android module declares `minSdk = 24`, `targetSdk = 36` and compile SDK **36.1** in [app/build.gradle.kts](app/build.gradle.kts). Install the matching Android SDK through Android Studio.

This checkout does not include a Gradle wrapper (`gradlew` or `gradle-wrapper.properties`). Use an appropriately configured Android Studio/Gradle environment; a bare `./gradlew` command cannot run from this checkout alone. Plugin versions are recorded in [gradle/libs.versions.toml](gradle/libs.versions.toml).

The debug signing configuration references a root `debug.keystore`, which is not tracked. Create/configure a local debug keystore before running that build variant. Release signing reads `KEYSTORE_PATH`, `STORE_PASSWORD` and `KEY_PASSWORD` from the environment.

## Source guide

[Map UI](app/src/main/java/com/example/ui/screens/MapScreen.kt) · [Room data layer](app/src/main/java/com/example/data) · [Overpass client](app/src/main/java/com/example/network) · [Unit tests](app/src/test) · [Instrumented tests](app/src/androidTest)

---

<div align="center">

**Find water. Understand the source. Keep useful places available offline.**

</div>

## Build entry points

Open [settings.gradle.kts](settings.gradle.kts) as the Android Studio project. [build.gradle.kts](build.gradle.kts) declares the root plugins, [gradle/libs.versions.toml](gradle/libs.versions.toml) pins build tooling, and [app/build.gradle.kts](app/build.gradle.kts) defines SDK and signing settings.

Run the `app` configuration on an emulator/device. Use the IDE's Gradle tasks for unit and instrumented tests; instrumentation requires a running device. Copying `.env.example` alone does not install the Android SDK, supply signing material or create the absent Gradle wrapper.
