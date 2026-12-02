# OSINT Scope (Android, Java + XML)

Open-source intelligence app for lawful investigations. Type a name, email, phone number, username, domain, IP, URL or any
keyword. The app detects the type and runs every applicable module in parallel, then shows all findings grouped and filterable.

Supports Android 10 - 16 (minSdk 29, targetSdk 35). No Android Studio needed: push to GitHub and Actions builds the APK.

## Build without Android Studio
1. Create a GitHub repository and upload everything in this folder (keep the `.github` folder).
2. Open the **Actions** tab, run **Build APK** (it also runs on every push).
3. Download the artifact **OsintScope-debug-apk**, unzip, install `app-debug.apk`.

## Build locally
Android Studio (Koala+) -> Open this folder -> Run. JDK 17.

## What it does
| Input | Modules |
|---|---|
| Any | Search-engine dorks on Google, Bing, DuckDuckGo, Yandex, Brave, Yahoo, Baidu; DuckDuckGo results fetched in-app; Google results via your own Custom Search key; social, image, news, leak-index and archive links |
| Name / keyword | Wikipedia, Wikidata, GitHub people search, derived-username check (deep) |
| Username | 24-site existence check, GitHub, direct profile links |
| Email | MX / SPF / DMARC, disposable and free-provider flags, EmailRep reputation, Gravatar profile and linked accounts, GitHub, local-part username check |
| Phone | Offline validation, region, line type, all number formats for dorks, WhatsApp / Telegram / caller-ID links |
| Domain / URL | DNS, RDAP registration, subdomains from certificates, website fingerprint and security headers (deep), Wayback captures |
| IP | Geolocation, ISP/ASN, RDAP ownership, reverse DNS, Shodan / Censys / AbuseIPDB / VirusTotal / GreyNoise links |

Quick scan = lighter and faster. Deep scan = more dorks, more pages, subdomains, archive history, derived usernames.
Force a type with a prefix: `user:john.doe`, `name:`, `domain:`, `phone:`, `email:`, `ip:`, `kw:`.

## Google results
Google blocks direct scraping, so in-app Google results use the official Custom Search JSON API.
Create a key and a Programmable Search Engine (search the whole web), then paste both in Settings. Everything else works without keys.

## Security design
- HTTPS only (network security config blocks cleartext, client rejects non-https URLs); timeouts and response size cap
- API keys in EncryptedSharedPreferences (AES-256, Keystore master key)
- `allowBackup=false`, backup and device-transfer rules exclude all app data
- FLAG_SECURE blocks screenshots and recents thumbnails (toggle in Settings)
- Optional app lock using the device screen lock (re-asks after 60 s in background)
- Strict input cleaning and length limit, parameterised SQLite, only http(s) links can be opened
- Clipboard copies are flagged sensitive on Android 13+
- Reports are written to cache, shared through FileProvider with temporary read grants, and contain a SHA-256 of the findings
- Receivers and activities not exported except the launcher

## Notes
- Results are leads, not proof. Username checks can return false positives on sites that answer 200 for every name.
- Public APIs apply rate limits (GitHub 60/hour, EmailRep and DuckDuckGo throttle). The Modules button shows what ran, skipped or failed.
- Add Hunter, HIBP, Shodan or other keyed APIs by creating a new class that extends `OsintModule` and registering it in `Modules.java`.
- Use only on public information and within the law.
