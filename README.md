# J.A.R.V.I.S. (Android — Kotlin & Jetpack Compose)

A native Android rewrite of `magige120/Jarvis`, built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Navigation Compose**, and **OkHttp**.

## Core Features
- **Three Operational Modes**:
  - **Agent Mode**: Observe→Think→Act UI automation via `AgentAccessibilityService`, screen hierarchy summarization, gestures (tap, scroll, type, back, home), and macro recording.
  - **Chat Mode**: Streaming OpenAI-compatible chat replies (Gemini, OpenAI, DeepSeek, OpenRouter, NVIDIA NIM, Ollama Local, or Custom) with session history replay.
  - **JARVIS HUD Mode**: Full-screen dark canvas with switchable **Arc Reactor** and **Hologram** visuals, animated armillary rings, vocal spectrum, drag/tap/double-tap controls, and 6 action pods.
- **Native Hardware & Sensors**:
  - Android `SpeechRecognizer` & `TextToSpeech` (with UK/IE/US voice presets, rate, and pitch controls)
  - Proximity-based **Air Gestures** (single wave, double wave, palm hover)
  - Accelerometer **Sentry Mode** watchdog with **Code Black** lockdown overlay
  - Live **Arc Reactor Charging Telemetry** (`BatteryManager` broadcast receiver)
  - Flashlight torch, media volume calibration, app launcher, diagnostics (RAM, storage, battery), and usage stats
- **Local Productivity & Memory**:
  - Tasks & To-Do, Calendar & Schedule, Notes & Knowledge Base, **Brain Dump** auto-sorter, and **Multi-Task Decoupler**
  - On-device **Long-Term Memory**, **Hermes Workflows**, and editable **`SOUL.md` / `USER.md` / `AGENT.md`** documents
- **Stark Superpowers**:
  - **Polyglot Diplomat** (AI translator + spoken output)
  - **Optical Solver** (math, explanation, summary, and code helper)
  - **Airspace & ISS Radar** (OpenSky Network & Open-Notify ISS APIs)
  - **LAN Security Audit** (local IPv4, ARP table, TCP port checks)
  - **Home Assistant** REST integration

## Build Notes
- Open in Android Studio or build with `./gradlew :app:assembleDebug`.
- Configure your preferred AI provider API key (or point to local Ollama) in **Settings → AI Provider**.
- Optional system permissions (Accessibility Service, Notification Listener, Microphone, Camera, Location, Usage Access) can be managed in **Settings → Permissions & Services**.
- Note: System-wide floating overlay bubbles, Shizuku privileged shell, and Edge-TTS WebSocket streaming from the original Flutter app were simplified to native Android `TextToSpeech` and in-app Compose overlays.
