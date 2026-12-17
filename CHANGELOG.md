# Changes

## 0.8.0

- Keep the original playtime baseline and accumulate local time across reconnects within the same service process. Exclude detected disconnects and pauses. After process death the local timer starts over.
- Clear stale library data on reconnect. Recheck the selection before resuming and discard superseded callbacks. Show missing playtime as unknown.
- Move server discovery off the session queue so a slow directory request cannot hold up Stop. Bound discovery time, response size, decoded message count and decompression. Reject invalid hosts and malformed fields.
- Give the wake lock a three-minute timeout and renew it while the session remains active. Active sessions can still increase battery use.
- Stop the game from the notification without disconnecting. Search by app ID, common initials or text without Turkish diacritics. Open the account panel to see recorded hours, last sync, current or previous session and recent connection events.
- Add offline checks for malformed packets, changed ciphertext, delayed resume, clock drift and search. A live Steam account and device-specific power management remain outside these checks.

## 0.7.0

First public source release. Full library, small icons, favorites, session recovery and opt-in encrypted sign-in storage enabled by default.
