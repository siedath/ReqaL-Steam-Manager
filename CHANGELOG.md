# Changes

## Windows 1.0.0 preview

- Add a portable x64 application with Turkish and English navigation, Steam Guard, optional DPAPI session storage, favorites, game status, recovery, local statistics and deals.
- Keep the Android package and stable update channel unchanged.

## 1.0.0

- Open directly in Library and add navigation, compact mode, themes and connection diagnostics.
- Track playtime goals, monthly activity and changes in Steam totals.
- Add an editable claim history, public wishlist lookup, price targets and optional library valuation.
- Add device authentication, encrypted local backups and signer checks for updates.
- Extend offline regression coverage for backups, offers, version comparisons and recovery.

## 0.10.2

- Mark owned offers and refresh the library after store visits. Distinguish title matches from Steam app IDs.

## 0.10.1

- Move statistics into the library and retire the launcher widget. Keep local totals and split new time by game and calendar day.
- Add a seven-day chart and tests for sessions crossing midnight.

## 0.10.0

- Add per-account session estimates and a home screen widget with separate Steam library playtime.
- Introduce optional hourly GamerPower notifications and manual claiming through the Steam store.
- Refresh the bilingual library, search controls, sign-in art and compact layouts.
- Test stale samples, interrupted sessions, giveaway filtering and Steam URL validation.

## 0.9.0

- Switch between Turkish and English and save list or cover view per account.
- Refresh the charcoal and orange interface and keep the full library visible without a subscription prompt or time allowance.
- Shorten pending recovery delays when Android reports a new default network. Preserve manual stop and other-device pause controls.
- Test seven days of simulated session time, network recovery and both languages offline.
- Install separately under `com.reqal.manager`. Sign in again on first launch.

## 0.8.0

- Keep the original playtime baseline and accumulate local time across reconnects within the same service process. Exclude detected disconnects and pauses. After process death the local timer starts over.
- Clear stale library data on reconnect. Recheck the selection before resuming and discard superseded callbacks. Show missing playtime as unknown.
- Move server discovery off the session queue so a slow directory request cannot hold up Stop. Bound discovery time, response size, decoded message count and decompression. Reject invalid hosts and malformed fields.
- Give the wake lock a three-minute timeout and renew it while the session remains active. Active sessions can still increase battery use.
- Stop the game from the notification without disconnecting. Search by app ID, common initials or text without Turkish diacritics. Open the account panel to see recorded hours, last sync, current or previous session and recent connection events.
- Add offline checks for malformed packets, changed ciphertext, delayed resume, clock drift and search. A live Steam account and device-specific power management remain outside these checks.

## 0.7.0

First public source release. Full library, small icons, favorites, session recovery and opt-in encrypted sign-in storage enabled by default.
