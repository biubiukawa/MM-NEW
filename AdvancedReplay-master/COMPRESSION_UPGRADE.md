# Zstd Compression Upgrade

## Overview
The plugin has been upgraded from Gzip to Zstd compression for better performance and reduced storage requirements. **Zstd compression is now mandatory** - the plugin will not start if Zstd cannot be loaded.

## Performance Improvements
- **Compression Speed**: 3-5x faster than Gzip
- **Decompression Speed**: 2-3x faster than Gzip
- **Compression Ratio**: 10-20% better than Gzip
- **Memory Usage**: Lower memory footprint

## Configuration
- **Compression Level**: 3 (optimal balance between speed and ratio)
- **Window Size**: Managed internally by Zstd-jni
- **Strategy**: Default balanced mode

## Backward Compatibility
- **Existing Gzip-compressed replay files are still supported for reading**
- The plugin automatically detects the compression format (Zstd or Gzip)
- **All new replays are saved using Zstd compression**
- No migration required for existing files

## Mandatory Zstd Requirement
The plugin now requires Zstd to function:
1. On startup, the plugin validates Zstd library availability
2. If Zstd fails to load, the plugin will refuse to start with a clear error message
3. This ensures consistent performance and compression benefits

## Error Handling
If Zstd cannot be loaded, you will see:
```
================================================
FATAL: Zstd native library failed to load!
This is a critical error - Zstd compression is required.
Error details: [specific error]
Please ensure:
1. You are using the correct JRE architecture (x64)
2. The native libraries are included in the JAR
3. No security manager is blocking native library loading
================================================
```

## Implementation Details
- Added `CompressionUtils` class with Zstd-only operations
- Added `CompressionInitializer` for startup validation
- Updated all saver implementations:
  - `DefaultReplaySaver` (local file storage)
  - `DatabaseReplaySaver` (MySQL storage)
  - `S3ReplaySaver` (S3 storage)
- Added Zstd JNI dependency (version 1.5.6-3)
- Included in shadow JAR **without relocation** (required for native libraries)

## Important Note on Relocation
Zstd JNI libraries cannot be relocated as it breaks the native library loading mechanism. The `com.github.luben` package is left in its original form to ensure proper native library loading.

## Testing
Run the `CompressionBenchmark` class to compare performance:
```bash
java -cp Replay.jar me.jumper251.replay.utils.CompressionBenchmark
```

## File Format Detection
The plugin uses magic number detection:
- Zstd: `0xFD2FB528` (for new files)
- Gzip: `0x1F8B` (for legacy files only)

This ensures seamless compatibility with existing replay files.

## Deployment Requirements
To ensure Zstd works correctly:
1. Use Java 8+ x64 architecture
2. Ensure no security manager blocks native library loading
3. The Zstd JNI libraries are automatically included in the shadow JAR
