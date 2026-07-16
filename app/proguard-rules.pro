# Room schemas resolved at compile time; no extra rules needed for V1.

# TensorFlow Lite (2.0) : l'interpréteur passe par du JNI, R8 ne voit pas tout.
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**
