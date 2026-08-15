<div align="center">

# 🌊 Hydromap

### Tactical Geo-Tracker for public drinking water

A native Android app that finds nearby drinking fountains and water sources using **OpenStreetMap / Overpass data**, wrapped in a futuristic radar-inspired interface.

![Kotlin](https://img.shields.io/badge/Kotlin-native-B125EA?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-API_24+-3DDC84?logo=android&logoColor=white)
![Room](https://img.shields.io/badge/Room-offline_cache-3DDC84)

</div>

---

## 🎯 Mission

Finding safe drinking water should be fast, visual, and useful even when connectivity is limited.

Hydromap turns nearby water infrastructure into an interactive tactical map, combining live geographic data with local caching and community contributions.

## ✨ Features

- 📡 **Radar-style map** — custom grid visualization with an intentionally tactical UI.
- 🌍 **OpenStreetMap integration** — queries Overpass data for nearby water sources.
- 🎚 **Adjustable search radius** — scan the area around the current location.
- 💧 **Water-source details** — potable status, cost, bottle-refill capability, accessibility and other attributes.
- ♿ **Fast filtering** — focus on potable or wheelchair-accessible locations.
- 📷 **Photo attachments** — attach device photos to newly registered sources.
- 🧭 **Navigation hand-off** — open a selected source in Google Maps.
- 🏅 **Gamification** — earn XP and progress through contribution levels.
- 🗄 **Offline regional cache** — keep selected source data locally through Room.

## 🧱 Tech stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose |
| Local persistence | Room |
| Geographic data | OpenStreetMap / Overpass API |
| Navigation | Google Maps hand-off |
| Build system | Gradle Kotlin DSL |

The repository also includes `.env.example` for local API configuration.

## 🚀 Build & run

### Requirements

- Android Studio
- Android SDK with API 24+ target/device support
- A physical Android device or emulator

### Setup

```bash
git clone https://github.com/xondell/hydromap.git
cd hydromap
```

Then:

1. Open the repository in **Android Studio**.
2. Allow Gradle to sync.
3. Copy the environment template:

```bash
cp .env.example .env
```

4. Add the required local API values, including `GEMINI_API_KEY` where configured by the project.
5. Run the app on an emulator or physical device.

## 📁 Repository structure

```text
hydromap/
├── app/                    # Android application module
├── gradle/                 # Gradle wrapper/configuration
├── .env.example            # Environment variable template
├── build.gradle.kts        # Root build configuration
├── gradle.properties
└── settings.gradle.kts
```

## 🧭 Product direction

Hydromap is designed around a simple loop:

```text
Discover → Inspect → Navigate → Contribute → Cache
```

That makes it useful both as a local utility and as a community-maintained map of hydration infrastructure.

---

<div align="center">

**Stay hydrated. Stay connected.** 🛰️

</div>
