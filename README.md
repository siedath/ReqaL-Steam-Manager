# ReqaL Steam Manager

## Windows desktop preview

[Windows x64 download and release notes](https://github.com/siedath/ReqaL-Steam-Manager/releases/tag/windows-v1.0.0) · [Setup, privacy and build instructions](desktop/README.md)

The portable Windows 10/11 application uses a separate window. It supports Steam Guard, library search, favorites, single-game sessions, local statistics and a deals feed. No administrator privileges are needed. The EXE is unsigned and has not been tested on a physical Windows machine.

## Android


An unofficial Android client for browsing a Steam library and tracking a single game session. Written in Java for Android 10 and later. Switch between Turkish and English from the sign-in screen or the library. [Türkçe kılavuz](README.tr.txt)

> **Account risk** — ReqaL can report a game as running without launching it. Valve prohibits artificially inflating playtime under [section 4.C of the Steam Subscriber Agreement](https://store.steampowered.com/agreement/#4). This can lead to account restrictions or termination. You can review the code and run the offline tests without signing in.

[What changed in 1.0.0](CHANGELOG.md) · [Recovery testing discussion](https://github.com/siedath/ReqaL-Steam-Manager/issues/1)

## Installing 1.0.0

Install over 0.9.0, 0.10.0, 0.10.1 or 0.10.2 with the same signing certificate. Tap **Statistics** in the navigation bar to see local session estimates, today, the last seven days, and totals by game. The cumulative counter carries over from 0.10.0. Detailed tracking begins with 0.10.1. Matching game reports expire after 90 seconds. Steam library playtime across devices is shown separately. Data is local to each account.

## Using 1.0.0

Open Home to check connection health. Long-press a game in Library to set a goal. Estimates use the past seven days. Statistics shows monthly activity and changes in Steam totals since the first baseline. A delayed Steam update can affect these numbers.

Deals can record a likely claim when a previously absent game appears in your library within 24 hours of a store visit. You still claim the game on Steam. The archive is editable and does not prove a purchase. Price alerts use Steam store data for Türkiye in USD. Public wishlist lookup sends your Steam ID to Steam. The optional library scan requests store details by app ID. Observed lows only cover sampled prices. Library values exclude missing prices and do not represent spending or resale value.

Use the app lock to require device authentication on return. Background sessions can continue. Encrypted backups merge supported local records and exclude login credentials. Keep the backup password safe. The update checker contacts GitHub and checks the package identity, version and signer before handing installation to Android.

## Free game alerts

Deals refreshes the library on open and on return from the store. Tap Sync to retry. Owned indicates library membership regardless of acquisition method. Steam app IDs take precedence. When no ID is available, a unique exact title match is labeled separately.

Open **Deals** to check the public [GamerPower](https://www.gamerpower.com/) feed. Enable notifications there for roughly hourly checks when Android allows network access. The boot permission keeps this optional schedule across restarts. It does not start a game. The feed receives no Steam credentials. A tap checks the provider's redirect and opens a Steam app page or searches the official store. Check eligibility and the final price before adding the game yourself. ReqaL never claims licenses. The filter looks for paid games advertised as free to keep and excludes common trials. It can miss offers or include inaccurate listings. Dollar amounts come from the feed and may differ from local prices.

There are no payments, subscriptions or daily time limits. ReqaL requests network state access to shorten a pending retry when the default network becomes available. It does not start a game on a network change. After a reboot or a force stop, reopen the app. Neither uninterrupted service nor credited hours are guaranteed.

## How it works

- Browse the full library in list or cover view, with search, per-account favorites and three sort orders.
- Compare elapsed time on the phone with changes in playtime returned by Steam. A matching game ID does not guarantee additional playtime.
- Recover from transient connection failures. A conflicting session on another device pauses recovery. Android power management, network loss and session revocation can interrupt it.
- A foreground notification displays the current status. A partial wake lock during active sessions can increase battery drain.

## Trust and storage

ReqaL is independent of Valve and has not undergone a security audit. The app handles credentials directly. Never share passwords, Steam Guard codes, tokens or unredacted logs with maintainers.

The client requests Steam's RSA key, encrypts the password locally and communicates with Steam over TLS. Artwork requests go to Steam content servers. There is no developer-operated login proxy. **Remember me is enabled by default.** It stores the account name, Steam ID and refresh token using AES-GCM with an Android Keystore key. Passwords and Guard codes are not intentionally persisted. Preferences also retain game IDs, account-specific settings and the last interruption reason.

**Durdur** stops the game report. **Bağlantıyı kes** disconnects the client. **Çıkış yap** removes the saved sign-in from this device. Clear app storage to remove preferences and cached artwork as well.

## Build from source

Use Linux with JDK 21, Bash, Python 3, curl, OpenSSL, zip and unzip. Install the Android SDK platform and build tools for API 35. Set ANDROID_HOME to the SDK directory.

~~~bash
mkdir -p tools
ln -s "$ANDROID_HOME/build-tools/35.0.0" tools/android-15
ln -s "$ANDROID_HOME/platforms/android-35" tools/android-35
curl -fL https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.39.0/ecj-3.39.0.jar -o tools/ecj.jar
sha256sum -c checksums.txt
~~~

Generate a signing key once. Keep it and its password private. Android requires the same signer for updates.

~~~bash
umask 077
if [ ! -e pass ] && [ ! -e signer.p12 ]; then
  openssl rand -hex 28 > pass
  keytool -genkeypair -alias reqal -keyalg RSA -keysize 3072 -validity 10000 -storetype PKCS12 -keystore signer.p12 -storepass:file pass -dname "CN=Local Build"
fi
bash verify.sh
~~~

For a full JDK installation you can skip the ECJ download and its checksum step. Run `REQAL_COMPILER=javac bash verify.sh` to use the same offline compiler path as GitHub Actions. This still verifies both bundled libraries.

## Offline checks

~~~bash
java -jar tools/ecj.jar -proc:none -1.8 -cp classes -d tests tests/*.java
java -cp 'tests:classes:lib/*' com.reqal.manager.Check
java -cp 'tests:classes:lib/*' com.reqal.manager.Regression
java -cp 'tests:classes:lib/*' com.reqal.manager.LanguageCheck
python3 tests/reconnect.py
# Optional 20-minute timer and encryption test
java -cp 'tests:classes:lib/*' com.reqal.manager.Soak
~~~

The APK is signed locally. A local build cannot update an installation signed with a different key. The recovery test runs selected service methods with a simulated scheduler, network and preference store. It cannot verify Android process recovery or live Steam behavior. Version 1.0.0 has not completed an end-to-end live Steam test.

## Contributing

For bug reports, include the Android version, device model, app version and whether the display was off. Please redact all personal information. Never post credentials or sensitive security findings in public issues.

Developed with AI assistance. Protocol references from [SteamDatabase/Protobufs](https://github.com/SteamDatabase/Protobufs/tree/master/steam). Steam and game artwork belong to their respective owners. The original project code is released under [Apache 2.0](LICENSE). See [NOTICE](NOTICE) for bundled libraries.
