# Fork APK signing and updates

The fork uses application ID `com.worphworph.fluffy.dualpane`, independently of upstream's `app.fluffy`. Keep this ID and the signing key unchanged. Increase the versionCode for each installable update.

The manually dispatched Android APK workflow uses Gradle's persistent build cache. It builds an unsigned ARM64 release and signs it in a separate job that never checks out or executes the source project. It verifies the package, release status, APK signature and pinned certificate fingerprint, then uploads the APK and SHA-256 checksum. It does not publish to Play or GitHub Releases.

One-time configuration before the first build:
* Create and securely back up a new PKCS12 Android signing keystore, alias `fluffy-dual-pane`, with a strong password used for both the keystore and key.
* Configure the repository Actions secret `FLUFFY_SIGNING` as `password:base64-of-pkcs12` (one line, no newline in the Base64).
* Set the repository Actions variable `FLUFFY_SIGNING_CERT_SHA256` to the lowercase 64-hex SHA-256 fingerprint of the signing certificate, with no separators.
* Never commit the keystore, password, tokens or other credentials. Do not replace the key for routine updates.

After the initial setup, every signed build must use the same certificate; if it changes, the workflow fails instead of delivering an APK that cannot update the installed fork.
