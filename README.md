# KeyzxThock

A native Android app concept for realistic mechanical-keyboard sounds from physical keyboards.

## Current foundation

- Native Android application scaffold (Java 17, Android Gradle Plugin 8.7.3).
- Accessibility service requests physical key-event filtering and passes events through.
- No Internet permission and no window-content retrieval.
- GitHub Actions debug APK build workflow.

## Planned next

1. Mechvibes-style soundpack importer (`config.json` + audio file).
2. Decode audio once and map configured millisecond segments to PCM.
3. Low-latency overlapping playback using `AudioTrack`.
4. Polished soundpack library, keyboard visualizer and audio controls.

## Build

Requires JDK 17, Android SDK Platform 35, Build Tools 35.0.0 and Gradle 8.9.

```bash
gradle assembleDebug
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

## Privacy

The prototype intentionally does not request Internet access or retrieve window content. Accessibility key-event filtering is a powerful Android capability; enable it only after reviewing and trusting the build.
