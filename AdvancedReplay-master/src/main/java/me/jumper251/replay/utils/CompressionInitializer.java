package me.jumper251.replay.utils;

/**
 * Initializes compression system and validates Zstd availability
 */
public class CompressionInitializer {
    
    /**
     * Initialize compression system - must be called during plugin startup
     * @throws RuntimeException if Zstd is not available
     */
    public static void initialize() {
        System.out.println("[ReplaySystem] Initializing compression system...");
        
        // This will throw an exception if Zstd is not available
        CompressionUtils.isZstdAvailable();
        
        // Test basic compression/decompression
        try {
            byte[] testData = "Zstd compression test".getBytes();
            byte[] compressed = CompressionUtils.compress(testData);
            byte[] decompressed = CompressionUtils.decompress(compressed);
            
            if (!java.util.Arrays.equals(testData, decompressed)) {
                throw new RuntimeException("Zstd compression test failed!");
            }
            
            System.out.println("[ReplaySystem] Zstd compression test passed!");
            System.out.println("[ReplaySystem] Compression system ready.");
            
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize Zstd compression", e);
        }
    }
}
