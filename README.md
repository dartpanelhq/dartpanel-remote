# DartPanel Remote

Android app: every server on one phone, and what [DartPanel](https://dartpanel.com) may do on each: full access,
monitoring only, or disconnected. Guide: https://dartpanel.com/docs/dartpanel-remote

- The phone connects straight to your servers over SSH. No account, no DartPanel server in between, no statistics.
- The list and the phone's keys are stored encrypted (AES-256-GCM, key in the Android Keystore).
- The password or key you enter is used once. The app places a key of its own that can only start
  `/usr/local/sbin/dartpanel-remote`, a small script that knows ten words and nothing else (`Gate.kt`).
- The server's fingerprint is compared before anything is sent.

## Parts
| File | What it does |
|---|---|
| `app/src/main/assets/web` | The screens. They have no network; `native.js` is the bridge |
| `MainActivity.kt` | Web view, phone lock, files, bridge |
| `Remote.kt`, `Model.kt` | The list, changes on one or many servers |
| `Ssh.kt`, `Gate.kt`, `Answer.kt` | Connection, what is placed on a server, reading its answer |
| `Vault.kt` | Encrypted storage and backup file |

## Build and test
`gradle testDebugUnitTest assembleDebug` (JDK 21, Gradle 8.13). `.github/workflows/test.yml` runs the shrunk app on an
emulator against real SSH servers with the real agent program (`test/e2e`).

## Licence
Apache License 2.0, see `LICENSE`. The names DartPanel and DartPanel Remote and their logo are not part of the licence.
Parts of others: JSch (BSD), Bouncy Castle (MIT), AndroidX (Apache 2.0), the font Blinker (SIL Open Font License 1.1).

Found a security problem? Write to app@dartpanel.com, please not in a public issue.
