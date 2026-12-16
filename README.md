<img src="docs/logo.png" width="120" alt="FreeView logo: a popcorn bucket wearing 3D glasses">

# FreeView

An Android app to find films and web series. No login and no ads.

## What it does

- Home page with trending, popular and top rated titles, titles from your country, and genres
- Search for films and series
- Details with cast, trailer, seasons and episodes
- IMDb and Rotten Tomatoes ratings, if you add an OMDb key
- "Where to watch", which shows the services that have the title in your country
- Watchlist, saved only on your phone
- 16 full films that are free and legal to watch, from the Internet Archive

FreeView does not play other full films or series. TMDB only gives information, pictures and trailer links. The free films are in the public domain or under a Creative Commons licence.

## Where the data comes from

| Service | Used for | Key |
|---|---|---|
| TMDB | Home page, search, details, trailers, where to watch | Free |
| OMDb | Ratings, and film search without TMDB | Free |
| TVmaze | Popular series, search and episodes without TMDB | None |

The app opens straight away, even with no keys. It then shows TVmaze series and the free films. With a TMDB key you get everything.

## Get your keys

**TMDB**

1. Make a free account at [themoviedb.org](https://www.themoviedb.org/signup).
2. Open [Settings, then API](https://www.themoviedb.org/settings/api) and ask for a key.
3. Copy the API key. The longer "API Read Access Token" also works.

**OMDb**

1. Ask for a free key at [omdbapi.com](https://www.omdbapi.com/apikey.aspx).
2. Open the link in the email they send, or the key will not work.

Then add the keys in one of these two ways:

- **In the app:** tap the i button on the home page, then "Use your own keys". They are saved only on that phone.
- **In the build:** copy `local.properties.example`, name the copy `local.properties`, and put the keys after `tmdb.key=` and `omdb.key=`.

`local.properties` is git-ignored. Never upload it. An APK built the second way has your keys inside it, so do not share that APK.

## Build it

You need [Android Studio](https://developer.android.com/studio), which includes Java and the Android SDK.

1. Open this folder in Android Studio and wait for it to finish syncing.
2. Press Run, with a phone connected or an emulator started.

Or use the command line. Set `JAVA_HOME` to Android Studio's `jbr` folder first:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
```

The APK is then at `app/build/outputs/apk/debug/app-debug.apk`. It works on Android 8.0 and newer.

## Build it on GitHub

Open Actions, choose "Build APK" and press "Run workflow". It makes a new release with the APK.

It uses these repository secrets, all optional: `TMDB_KEY`, `OMDB_KEY` and `KEYSTORE_BASE64`. In a private repository the two API keys always go into the APK. In a public one they go in only if you tick the box when you run it, because anyone who downloads the APK could copy them.

## Tests

Run the tests with `.\gradlew.bat testDebugUnitTest`.

## If the app cannot reach TMDB

Some Indian networks block TMDB. The app tries both of TMDB's addresses. If it still fails, try another network. Until then the app shows TVmaze series and the free films. Trailers and where-to-watch need TMDB.

## Credits

- This product uses the TMDB API but is not endorsed or certified by TMDB.
- Ratings and backup film data come from [OMDb](https://www.omdbapi.com).
- Backup series data comes from [TVmaze](https://www.tvmaze.com), under CC BY-SA.
- Where-to-watch data comes from JustWatch, through TMDB.
- Free films are streamed from the [Internet Archive](https://archive.org).
- Big Buck Bunny and Elephants Dream are by the Blender Foundation, under Creative Commons Attribution.

Built with Kotlin, Jetpack Compose, Media3, Coil and OkHttp.
