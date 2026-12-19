# PingX Android — v0.3.0 beta

PingX is an Android gaming-network diagnostics app with an embedded WireGuard client engine.

## Implemented
- Android Kotlin + Jetpack Compose app.
- Game profile selector (currently a label only; per-game split routing is not implemented yet).
- Wi-Fi/cellular diagnostics using TCP connect-time samples.
- Official WireGuard Android tunnel library integration (wireguard-go userspace backend).
- Import a WireGuard .conf profile through Android's document picker.
- Parse and validate the selected profile before enabling Connect.
- Request Android VPN consent through VpnService.prepare.
- Start and stop the WireGuard tunnel through GoBackend.
- VPN status/error feedback.
- WireGuard private keys are held in memory only by this app version; the app does not save imported config text to persistent storage.

## Not included yet
- No PingX-operated relay server is deployed.
- No free relay is bundled.
- No automatic route scoring or relay switching.
- No per-game split tunneling yet.
- No claim that this version reduces in-game ping.

## Use the VPN engine
1. Obtain a WireGuard client configuration (.conf) from a server you own or a trusted VPN provider.
2. Open PingX and choose **Import WireGuard Config**.
3. Review the Android VPN consent dialog and approve only if you trust the configuration source.
4. Tap Connect. The tunnel will only route traffic according to the imported profile's AllowedIPs.
5. Tap Disconnect to stop the tunnel.

A configuration file contains a private key. Never share it in screenshots, chat, public repositories, or support requests. Do not import random profiles.

## Build
GitHub Actions builds a debug APK on pushes to main. Open the Actions tab and download the `PingX-debug-APK` artifact after a successful run.

## Dependencies
- WireGuard Android tunnel library: `com.wireguard.android:tunnel:1.0.20260102` (Apache-2.0).
- Android VPN integration follows Android's VpnService consent and service model.

## Next milestones
1. Deploy and benchmark PingX-owned relay nodes (initial candidates: Algeria/Marseille/Frankfurt; locations are not yet provisioned).
2. Provision per-user WireGuard keys securely.
3. Implement backend relay health and latency checks.
4. Implement explicit per-game app routing and verify supported games' package IDs.
5. Add connection telemetry, reconnect handling, DNS/IPv6/MTU tests, and fail-safe behavior.
