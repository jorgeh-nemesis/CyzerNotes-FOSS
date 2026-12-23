# Cyzer Notes R8 rules.
#
# Room, SQLCipher (net.zetetic.database.**), WorkManager-style libraries and AndroidX ship their own
# consumer rules; only app-specific needs are listed here.

# Tink (used by androidx.security:security-crypto) references compile-time-only annotations that
# are not shipped with the app.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn javax.annotation.concurrent.**

# Keep line numbers so release crash traces stay readable with the mapping file; hide the file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
