# Libraries bring their own rules. Readable line numbers for crash reports:
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# An annotation that Play's review library mentions but does not ship. It has no effect at run time.
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite
