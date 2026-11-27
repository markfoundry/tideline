# Glance instantiates ActionCallback classes by reflection with a no-arg constructor.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { public <init>(); }

# Glance schedules its updates through WorkManager, whose Room database is created by reflection.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { <init>(); }
