# PingX Android — v0.2.0

Android Kotlin + Jetpack Compose starter project.

## Implemented
- Game profile selector (UI only).
- Detect validated Wi-Fi and cellular networks.
- Select Wi-Fi, mobile data, or both available connection types.
- Bind TCP connection tests to the selected Android Network.
- Five connection attempts against Cloudflare, Google, and Quad9 on TCP port 443.
- Median TCP connection setup time, adjacent-sample variation estimate, and failed-attempt percentage.

## Measurement limitations
These values are TCP connection setup times, not ICMP ping or actual in-game latency. The variation is an approximate jitter indicator. Failed TCP attempts are not true packet loss measured from a continuous stream. This MVP does not route game traffic.

## Build
Open in Android Studio with Android SDK 35 and run the app. Minimum Android version is API 26 (Android 8).

## Next stage
Implement a secure tunnel using Android VpnService and a real relay server. This requires a maintained tunnel protocol, server endpoint and keys, forwarding service, DNS and IPv6 handling, MTU management, reconnect logic, per-app routing, explicit VPN consent, and safe fallback. No nonfunctional VPN toggle is included.
