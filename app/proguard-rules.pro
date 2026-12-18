# SQLCipher uses JNI; keep its classes and native method names.
-keep class net.zetetic.database.** { *; }
-keepclassmembers class net.zetetic.database.** { native <methods>; }
# Room entities/DAOs are generated and kept by Room's own consumer rules.
