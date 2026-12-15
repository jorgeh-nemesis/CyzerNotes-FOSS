# Releasing Cyzer Notes

This is the maintainer procedure for producing and publishing a signed Cyzer
Notes APK.

## Signing key

All Cyzer Suite apps are signed with the same release key:

- Keystore: `~/.android/cyzer-suite-signing/release.keystore`
- Alias: `cyberpass`
- Certificate SHA-256:
  `57:AD:4C:6E:22:75:2E:D4:99:CF:37:D5:AD:FF:8F:06:6F:90:08:68:AE:EE:FF:94:3B:A2:34:87:5F:B2:0A:5C`

The keystore and its passwords must never be committed. Keep an offline backup;
losing the key prevents future updates to every installed copy.

This app has no Gradle signing config, so `assembleRelease` produces an
unsigned APK that must be aligned and signed with `apksigner`.

## Procedure

1. Update `versionCode` and `versionName` in `app/build.gradle.kts`, plus the
   version line, download section and `CHANGELOG.md`.
2. Run the checks:

   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```

3. Build the unsigned release:

   ```bash
   ./gradlew clean :app:assembleRelease
   ```

4. Align and sign it:

   ```bash
   cd /tmp/opencode
   zipalign -p -f 4 \
     "/path/to/Cyzer Notes/app/build/outputs/apk/release/app-release-unsigned.apk" \
     CyzerNotes-v1.0.0-aligned.apk
   apksigner sign \
     --ks ~/.android/cyzer-suite-signing/release.keystore \
     --ks-key-alias cyberpass \
     --out CyzerNotes-v1.0.0.apk \
     CyzerNotes-v1.0.0-aligned.apk
   rm CyzerNotes-v1.0.0-aligned.apk
   sha256sum CyzerNotes-v1.0.0.apk > SHA256SUMS.txt
   ```

5. Verify the signature and manifest:

   ```bash
   apksigner verify --verbose --print-certs CyzerNotes-v1.0.0.apk
   aapt2 dump badging CyzerNotes-v1.0.0.apk | head -3
   ```

   The certificate digest must match the fingerprint above.

6. Commit the version and documentation changes, then tag and publish:

   ```bash
   git tag -a v1.0.0 -m "Cyzer Notes v1.0.0"
   git push origin main v1.0.0
   gh release create v1.0.0 \
     --repo jorgeh-nemesis/CyzerNotes-FOSS \
     --title "Cyzer Notes v1.0.0" \
     --notes-file /tmp/opencode/CyzerNotes-v1.0.0-notes.md \
     /tmp/opencode/CyzerNotes-v1.0.0.apk /tmp/opencode/SHA256SUMS.txt
   ```

7. Re-download the published asset and repeat the signature and checksum
   verification.
