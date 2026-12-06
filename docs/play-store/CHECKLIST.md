# Publishing LootChime on Google Play

Status as of 6 December 2026. ✅ done in the project · 🔲 yours to do · ⚠️ decide first

## 1. Decisions (made)

- ✅ **Package name:** `app.lootchime`. It can never change after the first upload.
- ✅ **Logo:** a gamepad with a notification badge on deep purple. The opener deals game covers onto a deck that folds into the logo.
- ⚠️ **Contact email** for the listing. It's shown publicly, so consider a separate address.

## 2. Build (done)

- ✅ `targetSdk 36`. New apps and updates must target Android 16 (API 36) since 31 August 2026.
- ✅ R8 shrinking on for release (APK 3.3 MB, debug is 21.5 MB). Tested on the phone: deals, carousel, game page, reviews, Deck/ProtonDB and back navigation all work.
- ✅ `versionCode 3`, `versionName 1.2`. Raise `versionCode` by one for every upload.
- ✅ Removed `USE_EXACT_ALARM`. Play allows it only for alarm-clock and calendar apps, and keeping it means a rejected declaration. Reminders now use Android's inexact while-idle alarm on Android 13 and later, which can fire a few minutes late. Android 12 and older still get exact alarms.
- ✅ Release signing reads `keystore.properties`. That file and `*.jks` are in `.gitignore`.

## 3. Create your upload key (once, on your Mac)

Run this in the project folder. It asks you to choose a password; keep it in your password manager.

```bash
keytool -genkeypair -v -keystore lootchime-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Then create `keystore.properties` next to `settings.gradle.kts`:

```
storeFile=lootchime-upload.jks
storePassword=YOUR_PASSWORD
keyAlias=upload
keyPassword=YOUR_PASSWORD
```

Back up `lootchime-upload.jks` somewhere safe and off this Mac. With Play App Signing, Google holds the real signing key. If you lose the upload key, Google can reset it, but that takes days.

Build the bundle to upload:

```bash
./gradlew bundleRelease
```

It goes to `app/build/outputs/bundle/release/app-release.aab`.

## 4. Play Console account

- 🔲 Create a developer account at play.google.com/console ($25 one-time). Choose **Personal**.
- 🔲 Verify your identity and a phone number. Your legal name is kept private on a personal account; the listing shows the developer name you pick, for example "TrendySloth1001".

## 5. Host the privacy policy

- ✅ Hosted on GitHub Pages from `docs/privacy.html`: https://trendysloth1001.github.io/lootchime/privacy.html

## 6. Closed test: 12 testers for 14 days (new personal accounts)

Personal accounts created after 13 November 2023 can't publish to production until a closed test has had at least 12 testers opted in continuously for the past 14 days.

- 🔲 Testing → Closed testing → create a track and upload the `.aab`.
- 🔲 Add testers by Google Group or an email list, then share the opt-in link.
- 🔲 Recruit 15 to 20 people, not exactly 12: if one leaves, the 14 days start again.
- 🔲 Ask testers to actually use the app. Developers report tests with almost no activity being turned down.
- 🔲 After 14 days, Dashboard → Apply for production. Google asks how you tested and what changed.

## 7. App content forms (Policy → App content)

| Form | Answer |
| --- | --- |
| Privacy policy | https://trendysloth1001.github.io/lootchime/privacy.html |
| Ads | No, the app has no ads |
| App access | All functionality is available without special access (no login) |
| Content rating | See below |
| Target audience | 18 and over is simplest; 13 and over also works. Don't include under-13 groups, or the Families policy applies. |
| News app | No. It shows game news on game pages but isn't a news app. |
| Data safety | See below |
| Government app | No |
| Financial features | None. It links to stores but doesn't sell or process payments. |
| Health | None |
| Advertising ID | No, the app doesn't use it |

### Data safety

- Does the app collect or share user data? **No.**
- Why: nothing reaches the developer. Requests go straight from the phone to public services, and data processed only on the device isn't "collected" under Play's definition.
- Encrypted in transit: **Yes**. All requests use HTTPS.
- Deletion: no account exists. Users clear app storage or uninstall.

### Content rating questionnaire

- Category: **All other app types**.
- Answer about the app's own content. Game artwork and trailers from stores can show violence or mature themes, so answer the violence and fear questions honestly ("depictions of violence in images and video from games"). Expect a Teen or PEGI 12 rating, which is normal for game-deal apps.
- User interaction: users can't chat with or share content to each other. Steam review text is shown read-only.
- Gambling, purchases and location sharing: no.

## 8. Store listing

Copy is in `docs/play-store/listing.md`. Still to make:

- ✅ 512 × 512 icon: `docs/play-store/graphics/icon-512.png`
- ✅ 1024 × 500 feature graphic: `docs/play-store/graphics/feature-graphic.png`
- 🔲 4 to 8 phone screenshots, cropped to 1260 × 2520

## 9. Risks worth knowing

- **Store logos and artwork.** These are used to identify stores, and the disclaimer is in the app and the listing. Keep them out of the icon and feature graphic.
- **Unofficial endpoints.** Epic's free-games feed, Steam store pages and Steam review comments aren't official public APIs. If one changes, that section of the app breaks until updated; that's not a Play problem but worth watching.
- **Review comments are unmoderated.** The app filters text art; offensive comments can still appear. If Play raises it, hide comments behind the "Show comments" tap (already the case) or remove them.
- **Reminders can be a few minutes late** on Android 13 and later (see section 2).

## 10. After launch

- Raise `versionCode` for each upload.
- Check Play Console → Quality → Android vitals for crashes. Line numbers are kept in release builds, so stack traces can be read.
- Next target-API bump: Play usually requires the new API level by 31 August each year.
