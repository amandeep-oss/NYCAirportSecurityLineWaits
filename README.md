<img src="images/play_store_512_rounded.webp" alt="NYC Airports Security Lines app icon" width="256" height="256"/> &nbsp;&nbsp;
<a href="https://play.google.com/store/apps/details?id=ca.amandeep.nycairportsecuritylinewaits&pcampaignid=pcampaignidMKT-Other-global-all-co-prtnr-py-PartBadge-Mar2515-1"><img src="images/play_store_qr_code.webp" alt="Get NYC Airports Security Lines on Google Play or scan the QR code" height="256"/></a>


# NYC Airports Security Lines

An Android app to see how long the security lines are at JFK, LGA & EWR airports.

Some features of the app:
* See each airport's security wait times at a glance.
* See the general line vs the TSA PreCheck line.

## Development
[![Build with Gradle](https://github.com/amandeepg/NYCAirportSecurityLineWaits/actions/workflows/gradle.yml/badge.svg)](https://github.com/amandeepg/NYCAirportSecurityLineWaits/actions/workflows/gradle.yml)

Install JDK 25 and Android SDK Platform 37.2, then run `./gradlew assembleDebug --quiet --console=plain` from the repository root.

Use `./gradlew :app:assembleFullRelease` to build only the regular release APK. The `assembleRelease` task builds both flavors.

Built with:
* 100% Kotlin
* UI in 100% [Jetpack Compose](https://developer.android.com/jetpack/compose)
* [Kotlin Flow](https://kotlinlang.org/docs/flow.html)
* [Android ViewModels](https://developer.android.com/topic/libraries/architecture/viewmodel)
* Framing screenshots with [framer](https://github.com/amandeepg/framer)

## App icon assets

The editable icon is `images/app_icon.svg`. Regenerate the launcher layers,
Play upload PNG, README icon, and QR badge with:

```sh
python3 scripts/generate_launcher_icons.py
python3 scripts/generate_readme_images.py
```

These scripts require `rsvg-convert`, ImageMagick, `qrencode`, and `zbarimg`.
The QR generator checks that the badge opens the app's Play listing, including
at the size displayed above. Its center keeps the Google Play triangle.

## Google Play release

The Play upload uses the `fullRelease` variant. Configure its existing upload key in
`.signing/upload.properties`, using `upload-signing.properties.example` as a template.
Keep the keystore and passwords out of Git. When entering passwords in a properties
file, escape any literal backslash as `\\`.

For Crashlytics-enabled releases, download the Android app configuration from the
[Firebase project](https://console.firebase.google.com/project/nyc-airports-security-lines/overview)
and place it at `app/google-services.json`. The file is ignored by Git. Debug builds
have automatic crash reporting disabled.

Build the signed bundle with:

```sh
./gradlew bundleFullRelease --quiet --console=plain
```

The output is `app/build/outputs/bundle/fullRelease/app-full-release.aab`.
The bundle build requires all four signing properties and an existing keystore.
Confirm its signing certificate matches the upload certificate in Play Console
before uploading it. Debug builds and `phonePreviewRelease` use the debug key.
Use `fullRelease` for Google Play.

## Screenshots
<a href="https://raw.githubusercontent.com/amandeepg/NYCAirportSecurityLineWaits/master/images/frames/output/airport_selection.webp"><img src="images/frames/output/airport_selection.webp" width="45%"/></a> 
<a href="https://raw.githubusercontent.com/amandeepg/NYCAirportSecurityLineWaits/master/images/frames/output/night_and_day.webp"><img src="images/frames/output/night_and_day.webp" width="45%"/></a> 
<a href="https://raw.githubusercontent.com/amandeepg/NYCAirportSecurityLineWaits/master/images/frames/output/jfk_prefetch.webp"><img src="images/frames/output/jfk_prefetch.webp" width="45%"/></a> 
<a href="https://raw.githubusercontent.com/amandeepg/NYCAirportSecurityLineWaits/master/images/frames/output/lga.webp"><img src="images/frames/output/lga.webp" width="45%"/></a> 

## DeltaDrop phone preview

Build **NYC Airports Test** (`ca.amandeep.nycairportsecuritylinewaits.phonepreview`) with

```sh
./gradlew :app:assemblePhonePreviewRelease --quiet --console=plain
```

The signed APK at `app/build/outputs/apk/phonePreview/release/app-phonePreview-release.apk` installs alongside the regular app with separate data. Use this variant for DeltaDrop.
