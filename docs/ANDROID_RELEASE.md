# Android release process

The distributable APK is deliberately restricted to the `arm64-v8a` ABI (Android ARMv8-A) and supports Android 7.0 / API 24 or newer. The GitHub Actions release workflow runs the unit suite, creates a signed release APK, verifies its signature and packaged ABI, then attaches the APK and a SHA-256 checksum to a GitHub Release.

## One-time signing setup

Android update installs must be signed by the same private key as the installed version. Keep this key under owner control, make an offline backup, and never commit it or paste it into a chat or workflow file. The release workflow expects a JKS file with alias `upload` and these repository Actions secrets:

- `RELEASE_KEYSTORE_BASE64` — the single-line base64 encoding of the JKS file.
- `RELEASE_STORE_PASSWORD` — the keystore password.
- `RELEASE_KEY_PASSWORD` — the private-key password.

Create the key once on a trusted machine. `keytool` prompts for passwords if they are omitted:

```sh
keytool -genkeypair \
  -storetype JKS \
  -keystore rama-unimal-release.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 3072 \
  -validity 10000 \
  -dname "CN=RAMA Unimal,O=Universitas Malikussaleh,C=ID"
```

Then, from a trusted terminal with `gh` authenticated and repository Actions-secret write access, enter the following commands. The keystore contents and passwords are read from local input; do not add them to Git:

```sh
base64 < rama-unimal-release.jks | gh secret set RELEASE_KEYSTORE_BASE64 --repo akunaiku2-ux/PU_KU
gh secret set RELEASE_STORE_PASSWORD --repo akunaiku2-ux/PU_KU
gh secret set RELEASE_KEY_PASSWORD --repo akunaiku2-ux/PU_KU
```

## Publish a release

After this workflow and its prerequisite code have been merged to the default branch, start **Android Release** from GitHub Actions (or run):

```sh
gh workflow run android-release.yml \
  --repo akunaiku2-ux/PU_KU \
  --ref main \
  -f tag=v1.0.0
```

Use a new `vMAJOR.MINOR.PATCH` tag for each release, and increase the Android `versionCode` before subsequent releases. The workflow refuses to overwrite an existing release. The generated release contains `RAMA-Unimal-<tag>-arm64-v8a.apk` and `checksums.txt`.
