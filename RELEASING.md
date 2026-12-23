# Releasing Xtra TV

A release is a version tag. GitHub Actions tests it, builds the APK signed with the release key and publishes it as a
GitHub release; Xtra TV finds it on its next start (or Settings → About → Check for updates now) and installs it.

## Cut a release

1. `main` is green on CI. CI builds the minified release but does not run it.
2. Start that build on a device: what R8 breaks at run time shows only there. With the release key (below) and the
   new version, it installs over the app already there: `.\gradlew :app:assembleRelease "-Pxtratv.version=0.2.0"` (without the
   quotes PowerShell splits it at the dot), then `adb install -r app/build/outputs/apk/release/app-release.apk`.
3. Write the notes as short lines starting with `- ` (the update dialog shows up to six), for example in `notes.txt`:

   ```
   - Chat beside the video is now the default
   - 7TV zero-width emotes
   ```

4. Tag a commit on `main` and push: `git tag -a v0.2.0 -F notes.txt`, then `git push origin v0.2.0`.
5. The **Release** workflow publishes `xtra-tv.apk` under Releases. Check the page and its notes.

Every release names its APK `xtra-tv.apk`, so https://github.com/AndrianLeah/xtra-tv/releases/latest/download/xtra-tv.apk
is always the newest one; the app's updater takes a release's first `.apk`, whatever its name.

Versions are plain `vX.Y.Z` with minor and patch below 100. The version code is `X*10000 + Y*100 + Z`, so every
release must be newer than the last; pre-release tags (`v0.2.0-rc1`) are refused by the build and never offered.

## The release key

Every release is signed with the same key, or Android refuses to install it over the previous version. The key is a
PKCS12 file, alias `xtratv`, whose key shares the store password. It lives outside this repository, with a second copy
kept apart from it; GitHub holds it in two Actions secrets:

- `RELEASE_KEYSTORE_BASE64`: the file, in Base64;
- `RELEASE_STORE_PASSWORD`: its password.

Losing the key means no more in-app updates: every later release would need an uninstall first (and a new sign-in).
Never commit it: `*.jks`, `*.keystore` and `signing.properties` are ignored.

A release build on a PC uses the key from the environment (`XTRATV_KEYSTORE`, `XTRATV_STORE_PASSWORD`) or from a
`signing.properties` with those two keys at the repository's root; without either it is signed with the debug key and
the build says it is not for publishing.
