\
# NEXUS Remote — starter v0.2

Two Android apps:
- `:controller` — accepts a Client pairing URL and reads status.
- `:client` — displays a QR containing a short-lived local pairing token and hosts a small HTTP status endpoint.
- `:shared` — shared models.

## Current functionality
- GitHub Actions builds Controller and Client APKs independently.
- Client creates a random pairing token each app launch.
- Client shows a QR code and local URL.
- Controller can accept the URL manually and fetch device name, Android version/API, battery percentage, charging state, and online status.
- The first pairing/status prototype is **same-Wi-Fi only**.

## Build locally
Requires JDK 17 and Android SDK Platform 36.

```bash
gradle :controller:assembleDebug
gradle :client:assembleDebug
```

## GitHub Actions
Push to `main`, then open Actions. Download the `nexus-controller-debug` and `nexus-client-debug` artifacts from the completed runs. Workflows can also be run manually.

## Try the LAN prototype
1. Install Client APK on the second phone and open it.
2. Connect both phones to the same trusted Wi-Fi network.
3. Copy the pairing URL displayed by Client.
4. Paste it into Controller and tap **Hubungkan perangkat**.
5. If connection fails, check that both phones are on the same LAN and the router does not isolate wireless clients.

The QR is generated on Client, but this starter currently uses manual URL entry on Controller; QR scanning is a later UI task.

## Important limitations
- This is an early LAN pairing/status prototype, not a complete remote-control product.
- The local HTTP endpoint uses cleartext HTTP on the LAN. The random token reduces casual access but is not a substitute for TLS; use only on a trusted private network and rotate the token if exposed.
- Do not expose port 8765 to the public internet.
- GitHub Actions is a build runner, not an always-on backend.
- Cross-network access needs a separate signaling/relay design. P2P often still needs STUN/TURN; TURN requires an always-on relay service.
- Screen capture requires Android MediaProjection consent. Remote interaction must be visible and explicitly user-authorized. This starter does not implement either.
