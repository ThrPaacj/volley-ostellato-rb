# ProGuard / R8 rules for Google Play Store release builds.

# Keep readable line numbers for Google Play Console crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room database & generated implementations.
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep class it.volley.ostellato.data.MatchWithTeams { *; }
-keep class it.volley.ostellato.data.StandingWithTeam { *; }
-dontwarn androidx.room.paging.**

# OkHttp / Okio optional platform classes referenced reflectively.
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Jsoup optional runtime references.
-dontwarn org.jsoup.nodes.**
-dontwarn org.jspecify.**
