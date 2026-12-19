# ReqaL Steam Manager for Windows

Windows 10/11 x64 preview. Download the EXE from the [Windows release](https://github.com/siedath/ReqaL-Steam-Manager/releases/tag/windows-v1.0.0). Check its SHA-256 before opening it. This portable build has no Authenticode signature. No administrator privileges or Go installation are needed to run it. Keep Windows security features enabled.

**Account risk.** ReqaL reports a selected game as running without launching it. Artificial playtime inflation can result in Steam account restrictions or termination. Read [section 4.C](https://store.steampowered.com/agreement/#4) before signing in.

## Using the preview

1. Double-click the EXE. The program opens Microsoft Edge in app mode, with your default browser as a fallback. Keep the window open or minimized during use. Closing it ends the session after a short grace period. Quit stops the program immediately.
2. Sign in with Steam and complete Steam Guard. Select Remember only on your own Windows account. Sign out removes the saved session.
3. Search the library, mark favorites with the star or select a single game. The timer starts only after Steam reports the selected game. Stop cancels the selection even during reconnection. Another active device can suspend the session.
4. Statistics are local estimates. Steam's library totals may differ. Deals queries GamerPower when opened. Title matches can be wrong. Check the region and price on Steam before claiming manually.

The desktop program has its own local records. It does not import Android sessions, goals, price alerts, biometric lock or encrypted backup files. Install new desktop builds manually.

## Privacy and testing

The embedded page communicates over a random loopback port with an origin check and a per-launch secret. Keep the window URL private. Sign-in goes directly to Steam over TLS. The app does not write passwords or Guard codes to disk. Optional session data uses Windows DPAPI for the current user. Favorites and time estimates are per-account JSON files in %LOCALAPPDATA%/ReqaL/Desktop. Game art comes from Steam's CDN. The deals request sends no sign-in data to GamerPower.

The protocol tests use a simulated Steam peer. The UI was exercised under Chromium on Linux. Native Windows launch, DPAPI, live authentication and long-running Steam behavior still need device testing.

## Build from this directory

Use Go 1.27.5 for the published build. Run these commands in PowerShell on Windows x64.

```powershell
go mod verify
go test ./...
go vet ./...
$env:CGO_ENABLED = "0"
go build -buildvcs=false -trimpath -ldflags="-s -w -H=windowsgui" -o ReqaL-Steam-Manager-Windows-x64-1.0.0.exe .
Get-FileHash .\ReqaL-Steam-Manager-Windows-x64-1.0.0.exe -Algorithm SHA256
```

On Linux use GOOS=windows and GOARCH=amd64 for the build only. The Linux launcher is a test harness without credential persistence. Dependency license notices are in licenses/.
