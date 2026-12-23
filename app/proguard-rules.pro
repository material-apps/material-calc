# Material Calc
# Keep rules are intentionally minimal. Add only what R8 cannot infer:
# Compose, AndroidX, and the manifest-declared activity keep what they need, and
# the app reaches classes only through Kotlin references (no reflection or
# by-name serialization), so release builds run with the default optimize rules.
