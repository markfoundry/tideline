# Glance instantiates ActionCallback classes by reflection with a no-arg constructor.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { public <init>(); }
