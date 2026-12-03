# AETHRA AI architecture

## Product direction
A local-first Android AI assistant with optional online providers. The app must clearly distinguish local inference from remote inference and never present placeholder text as a model output.

## Android foundation
- Kotlin + Jetpack Compose native interface.
- Local chat persistence is implemented for the MVP using app-private SharedPreferences with JSON serialization. A future Room migration is planned for multi-conversation history and search.
- WorkManager is planned for resumable model downloads and integrity checks.
- Storage Access Framework is planned for user-selected model storage.
- A provider interface will isolate UI from inference engines.
- Runtime adapters are selected only after verifying exact model artifacts, licenses, Android support and device memory needs.

## Runtime integration sequence
1. Define model discovery, load/unload, generation, cancellation and capability reporting.
2. Evaluate LiteRT-LM and llama.cpp against exact official model artifacts.
3. Integrate one verified text model end-to-end.
4. Add vision, audio and video only when the runtime supports those exact modalities on Android.
5. Add downloads, SHA-256 checks, storage management and safe cancellation.
6. Migrate chat storage to Room when multiple conversations, search and metadata are introduced.

## Device safeguards
Never silently download multi-gigabyte models. Show exact size, free-storage requirement, license, supported modalities and device-memory guidance before installation. Block unsafe loads and provide a clear fallback.

## Supervised coding-agent harness

The first coding-agent slice is an on-device, human-approved workflow:
1. The user selects a project directory using the Android Storage Access Framework.
2. The harness reads a bounded set of supported text/source files, excluding generated folders and sensitive filenames.
3. The installed local Gemma session receives the task and project snapshot and returns a strict JSON file-change proposal.
4. The UI shows the summary and changed paths. No file is written until the user checks the approval control.
5. Existing files are copied to `.aethra_backups/` before replacement. Path traversal, unsupported file extensions, duplicate paths and oversized patches are rejected.

The harness deliberately has no shell, terminal, Git, build, test, network, or deployment tool. It cannot claim a build passed. A later phase can add isolated command execution and iterative tool calls only behind explicit permissions and platform-specific execution support.

## Current status
Implemented: Compose chat UI, local Gemma 4 E2B LiteRT-LM inference adapter, model catalogue/download foundation, local chat persistence, and the supervised coding-agent proposal/apply workflow. Still pending: physical-device validation of model inference and coding-agent patch quality, full download checksum enforcement across all model entries, multi-conversation management, document/media inputs, and online provider settings.
