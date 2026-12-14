# Putting Bomb 3D Simulator on Google Play (Android)

The same `app` folder also makes an Android app. The last steps need a grown-up, because Google requires:

- a **Google Play Console** developer account (play.google.com/console; a one-time $25 fee, and the account holder must be 18+)
- **Android Studio** (free, works on Mac, Windows or Linux) and **Node.js** (free from nodejs.org)
- No Mac needed for Android.

## What's in this folder for Android

| File | What it is |
|---|---|
| `android/` | The Android Studio project |
| `www/` | The finished offline game (the same one the iPhone app uses) |
| `build.py` | Rebuilds `www/` from the game. Run it after every game update |
| `package.json`, `capacitor.config.json` | Capacitor settings, now with Android included |
| `store/google-play/icon-512.png` | The Play Store icon (512 × 512) |
| `store/google-play/feature-graphic-1024x500.png` | The big banner at the top of the Play Store page |
| `store/google-play/phone-*.png` | Phone screenshots (1080 × 2160) |
| `store/google-play/tablet-*.png` | Tablet screenshots (1536 × 2048) |
| `store/listing.md` | The description text (the same words work for Google Play) |
| `store/privacy-policy.html` | Privacy policy (the app collects no data) |

## Step 1: open the Android project

The Android Studio project is already made: it's the `android/` folder (with the bomb app icon and an orange loading screen). On your computer, get this repository, open a terminal in this `app` folder and run:

```
npm install
npx cap sync android
npx cap open android
```

(`npm install` downloads Capacitor, and `cap sync` copies the game into the Android project. Both are needed because those files aren't stored in the repository.) Android Studio opens the project. Let it finish "Gradle sync" (the progress bar at the bottom), which can take a few minutes the first time. If `cap open` can't find Android Studio, open Android Studio yourself and choose **Open**, then pick the `app/android` folder.

## Quick test on your own phone (no Play account needed)

1. On the Android phone: **Settings › About phone**, tap **Build number** 7 times to turn on Developer options. Then in **Settings › System › Developer options**, turn on **USB debugging**.
2. Plug the phone into the computer with a USB cable and tap **Allow** on the phone.
3. In Android Studio, pick your phone in the device menu at the top and press the green ▶ button. The game installs and opens on your phone.

## Step 2: set it up

1. Change the app ID from `com.example.bomb3dsimulator` to your own (for example `com.yourname.bomb3d`) in **both** `capacitor.config.json` and `android/app/build.gradle` (`applicationId`). Google never lets you change it after the first upload.
2. The app icon and loading screen are already set. To change the icon, right-click `app/res` in Android Studio and choose **New › Image Asset**.

## Step 3: make the upload file

1. In Android Studio choose **Build › Generate Signed App Bundle or APK › Android App Bundle**.
2. Click **Create new…** to make an upload key. **Save the key file and its passwords somewhere safe.** You need the same key for every future update.
3. Choose **release**. You get a file called `app-release.aab`.

## Step 4: put it on Google Play

1. In Play Console, click **Create app**. Name: *Bomb 3D Simulator*, type: *Game*, *Free*.
2. **Main store listing:**
   - *Short description* [80]: `Grab the bomb, pass it before it goes BOOM, and save the city!`
   - *Full description* [4000]: paste the Description from `store/listing.md`
   - Upload the icon, feature graphic, phone and tablet screenshots from `store/google-play/`
   - Category: **Games › Action**
3. **App content** (Policy section), answer these:
   - *Privacy policy:* the link to your hosted `privacy-policy.html`
   - *Ads:* No ads
   - *Target audience:* this game is made for kids, so pick the ages that include children. Google then applies its **Families policy**: the app must have no ads SDKs and collect no data, which this app already does.
   - *Data safety:* "No data collected" and "No data shared"
   - *Content rating:* fill in the questionnaire, answering *cartoon/fantasy violence* for the bombs, "no" to the rest
4. **Testing first:** new personal developer accounts must run a **closed test with at least 12 testers for 14 days** before going public. Make a closed testing track, upload `app-release.aab`, and invite family and friends by email.
5. After the test, go to **Production › Create new release**, upload the `.aab`, and **Send for review**. Google usually answers within a few days.

## Updating the app later

```
python3 build.py
npx cap sync android
```

Raise `versionCode` (by 1) and `versionName` in `android/app/build.gradle`, build a new signed bundle with the **same key**, and upload it as a new release.

## Good to know

- Works on Android phones and tablets (Android 5.1 and newer, which is what Capacitor 6 supports), with touch controls. Works offline.
- **Multiplayer, the all-time leaderboard and photo saving** only work in the claude.ai version, so the app is single-player and the leaderboard shows your own best scores.
- Progress is saved on each device separately.
- The app has no ads, no in-app purchases, no accounts and collects no data.
