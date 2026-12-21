# Keep Room Entities and DAOs
-keep class com.example.businessmanagement2.data.local.entity.** { *; }
-keep class com.example.businessmanagement2.data.local.dao.** { *; }

# Keep Retrofit DTOs and API Services
-keep class com.example.businessmanagement2.data.remote.** { *; }

# Keep Hilt Workers and Generated Components
-keep class com.example.businessmanagement2.data.repository.SyncWorker { *; }
-keepattributes *Annotation*,Signature,InnerClasses

# Keep ML Kit Barcode classes
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
