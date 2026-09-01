# Sample Manager Pro does not use shrinking/minification in release by default.
# Add project specific ProGuard rules here if needed.

# --- F-Droid reproducible-build hints ---
# Keep the ServiceLoader registrations so R8 does not reorder them non
# deterministically across builds. Harmless while minification is off.
-keep class kotlinx.coroutines.CoroutineExceptionHandler
-keep class kotlinx.coroutines.internal.MainDispatcherFactory
