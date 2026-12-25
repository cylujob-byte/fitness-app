# Fitness Assistant

A strength-training log for Android that combines **Health Connect** data with **on-device AI**.
It tracks workouts, suggests when to add weight, estimates how ready you are to train, and writes a weekly review offline with Gemini Nano.

<p align="center">
  <img src="docs/screenshots/home.png" width="22%" alt="Home" />
  <img src="docs/screenshots/workout.png" width="22%" alt="Workout" />
  <img src="docs/screenshots/review.png" width="22%" alt="Weekly review" />
  <img src="docs/screenshots/photos.png" width="22%" alt="Progress photos" />
</p>

## Features

- **Workout logging**: sets, reps and weight, rest timer, pausable workout clock, live training volume
- **Programs**: split-based programs with exercise pools, editable exercise library
- **Progression advice**: double progression in an 8–12 rep range, next-set weight suggestions, warm-up sets
- **Progress tracking**: estimated one-rep max (e1RM) charts per exercise, training calendar, body weight log
- **Readiness**: daily readiness score from Health Connect (sleep, heart rate, resting heart rate, steps), plus an in-workout RPE check
- **Health Connect sync**: completed workouts and calories burned are written back to Health Connect
- **AI weekly review**: written by Gemini Nano on the device through the ML Kit GenAI Prompt API, fully offline, streamed to the screen as it is generated
- **Progress photos**: CameraX capture with zoom levels and a tilt-sensor level guide for consistent angles, side-by-side comparison
- **Equipment**: equipment setups, kg / lb units, plates per side

## Tech stack

| Area | Libraries |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose, Material 3, Navigation Compose, Coil |
| Architecture | Multi-module, Clean Architecture layering, MVVM |
| Dependency injection | Hilt |
| Persistence | Room (exported schemas, AutoMigration) |
| Async | Coroutines, Flow |
| Platform APIs | Health Connect, CameraX, device tilt sensor |
| On-device AI | ML Kit GenAI Prompt API (Gemini Nano) |
| Testing | JUnit |

## Architecture

```mermaid
graph TD
    app[":app<br/>Compose UI, ViewModels, AI coach"]
    data[":core:data<br/>Room, Health Connect, repository implementations"]
    domain[":core:domain<br/>Pure Kotlin: models, repository interfaces, training logic"]
    reorder[":core:reorder<br/>Drag-to-reorder for Compose lists"]

    app --> data
    app --> domain
    app --> reorder
    data --> domain
```

- **`core:domain`** is a plain Kotlin/JVM module with no Android dependency, enforced by the compiler. It holds the models, the repository interfaces and the training logic (progression, readiness, e1RM, calories).
- **`core:data`** implements those interfaces with Room and Health Connect, and binds them with Hilt.
- **`app`** depends only on the interfaces, so implementations can be swapped or faked. The AI coach sits behind a `CoachEngine` interface for the same reason.

## Testing

88 unit tests cover the training logic in `core:domain` (progression rules, readiness, loads, RPE checks, calendar, calories) and the seed data in `core:data`. Because the domain layer is pure Kotlin, the tests run on the JVM without an emulator.

```bash
./gradlew test
```

## Data safety

- The database has gone through 12 schema versions. Schemas are exported to `core/data/schemas`, and upgrades use Room AutoMigration.
- `versionCode` is derived from the git commit count, so Android refuses to install an older build over a newer one.
- If an older build still ends up reading data written by a newer one, the app stops and explains instead of opening the database.

## Requirements

- Android 12 (API 31) or later
- [Health Connect](https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata) for readiness and workout sync
- The AI weekly review needs a device that supports Gemini Nano through AICore; on other devices the feature is unavailable and the rest of the app works normally

## Build

```bash
git clone https://github.com/cylujob-byte/fitness-app.git
cd fitness-app
./gradlew assembleDebug
```

## Development notes

Built with AI-assisted development. I owned the requirements, architecture decisions and code review.
