# Regole aggiuntive per R8 (GeckoView e Compose portano già le loro).
# Classi dell'app usate da GeckoView tramite interfacce: mantenute per sicurezza.
-keep class app.neonix.browser.** { *; }
-dontwarn org.mozilla.**
