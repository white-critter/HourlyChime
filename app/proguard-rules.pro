# HourlyChime ProGuard / R8 rules
# Preserve persisted DataStore and Intent-extra enum names across app updates
-keep enum com.hourlychime.domain.ChimeMode { *; }
-keep enum com.hourlychime.domain.ChimeSound { *; }
-keep enum com.hourlychime.domain.VibrationPattern { *; }
-keep enum com.hourlychime.domain.SoundStream { *; }
-keep enum com.hourlychime.domain.VibrationChannel { *; }
