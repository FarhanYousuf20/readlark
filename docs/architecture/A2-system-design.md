# A2 System design

Everything runs on the phone. The only outside contact is a one-time voice download, so most of this design is about surviving the phone itself: screen off, slow chips, heat, low storage and process death. Details live in `docs/ARCHITECTURE.md` (§3–§14).

## System context and components

```mermaid
flowchart LR
  user([Listener]) --> ui[Compose UI]
  car([Headset, lock screen, car]) <--> session[MediaSession + SessionPlayer]
  subgraph Phone [Audio Reader on the phone]
    ui --> vm[ViewModels]
    vm <--> service[PlaybackService\nmediaPlayback FGS]
    service --> session
    service --> exo[ExoPlayer\nwaiting-placeholder playlist]
    service --> sched[Scheduler\nR, watermarks, thermal]
    sched --> host[SynthHost\nin-process v1, :synth v1.1]
    host --> engines[Synthesizer ladder\nKokoro GPU/CPU, Phonon, system]
    engines --> store[SegmentStore\nWAV files + index]
    store --> exo
    vm --> text[Text pipeline\n:text, pure JVM]
    text --> pdf[AndroidX PDF\nsandboxed process]
    vm --> db[(Room + DataStore)]
    vm --> models[ModelSource]
  end
  models -->|HTTPS, once| gh[(GitHub release asset)]
  models -->|mirror| hf[(Hugging Face)]
  models -->|play flavor| pad[(Play Asset Delivery)]
  engines -.-> systts[(System TTS engine)]
```

What talks to what: the UI never talks to engines or files directly; it sends commands through `MediaController` and reads state. Only `SegmentIndex` deletes audio files. Only `ModelSource` touches the network.

## Core flow 1: open a document and press play

```mermaid
sequenceDiagram
  actor U as Listener
  participant UI as Reader screen
  participant T as Text pipeline
  participant S as PlaybackService
  participant Sc as Scheduler
  participant E as Synthesizer
  participant St as SegmentStore
  participant X as ExoPlayer
  U->>UI: open document
  UI->>T: extract current page + 3
  T-->>UI: speech units with anchors
  UI->>S: prepare(doc, saved anchor) and warm up engine
  U->>UI: tap play
  UI->>S: play (user command)
  S->>X: playlist = current unit + next 8 (placeholders)
  S->>Sc: fill from current unit, P0 first
  Sc->>E: synthesize(first clause)
  E->>St: write .tmp, fsync, rename
  St-->>X: SegmentReady unblocks open()
  X-->>U: audio starts (target under 1.5 s)
  loop while playing
    Sc->>E: next units until buffer target
    X->>S: onMediaItemTransition, slide window, save anchor
  end
```

## Core flow 2: tap a sentence (seek)

```mermaid
sequenceDiagram
  actor U as Listener
  participant S as PlaybackService
  participant Sc as Scheduler
  participant E as Synthesizer
  participant X as ExoPlayer
  U->>S: seek to unit N
  S->>Sc: epoch + 1, target N at P0
  Sc->>E: cancel running job unless it is N
  S->>X: rebuild window from N (cached units play at once)
  Sc->>E: synthesize N if missing
  E-->>X: N ready, playback resumes
  Note over S,X: Older audio is never deleted, so jumping back is free
```

## Core flow 3: generation falls behind

```mermaid
sequenceDiagram
  participant Sc as Scheduler
  participant X as ExoPlayer
  participant UI as UI
  Sc->>Sc: ahead under 20 s, run urgent, pause page rendering
  Sc->>UI: predicted deficit D seconds
  UI-->>UI: show Preparing audio, D s
  X->>X: reaches a placeholder, STATE_BUFFERING at sentence end
  Note over X: wake lock and foreground service stay valid
  Sc-->>X: segment ready, playback continues by itself
```

Import and voice download are straight sequences, described step by step in R3 (flows) and A4 (download contract).

## Offline behaviour

| Works offline | Needs a network |
| --- | --- |
| Everything: import, reading, all downloaded voices, system voices marked offline, highlighting, resume | Only the voice download (and online-only system voices, which the app skips) |

Nothing queues for later, because nothing is sent anywhere.

## Sync and multiple devices

None by design: no account, no server. Android Auto Backup carries the library and positions to a new phone; PDFs are re-imported and match by SHA-256, so the saved position returns.

## Background work and OS limits

| Limit | Handling |
| --- | --- |
| Doze and app standby | Synthesis only runs inside the `mediaPlayback` foreground service while playing or buffering; `WAKE_MODE_LOCAL` |
| Android 17 background audio hardening | Playback only ever starts from a user command or media button; never `play()` from the background (I5) |
| Notifications (Android 13+) | Asked at first play; playback works without it |
| Exact alarms | Not used; the sleep timer runs inside the service |
| Foreground service declaration | `mediaPlayback` type + Play Console declaration |
| Heat | Thermal ladder: stop extra fill at MODERATE, minimum buffer at SEVERE, stop synthesis at CRITICAL |

## Scalability

There is no server to break. Load grows only on the model download hosts.

| Monthly active users | New voice downloads a month *(A: 30% of MAU are new, 60% of them download Kokoro at 295 MB)* | Traffic | Where it breaks first | Fix |
| --- | --- | --- | --- | --- |
| 1,000 | 180 | \~53 GB | Nothing | — |
| 10,000 | 1,800 | \~530 GB | GitHub release bandwidth is free but rate limits are unpublished *(A)* | Hugging Face as automatic second mirror |
| 100,000 | 18,000 | \~5.3 TB | Unclear fair-use on free hosts | Play builds use Play Asset Delivery (free, Google-hosted); add a CDN mirror only if a host objects |
