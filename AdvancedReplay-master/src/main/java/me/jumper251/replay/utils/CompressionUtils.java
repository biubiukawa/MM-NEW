package me.jumper251.replay.utils;

import com.github.luben.zstd.Zstd;
import com.github.luben.zstd.ZstdInputStream;
import com.github.luben.zstd.ZstdOutputStream;

import java.io.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Utility class for compression/decompression operations
 * Supports both Zstd (preferred) and Gzip (legacy) for backward compatibility
 */
public class CompressionUtils {
    
    // Zstd configuration for balanced performance
    private static final int ZSTD_COMPRESSION_LEVEL = 3; // Good balance of speed/ratio
    
    // Flag to track if Zstd is available
    private static Boolean zstdAvailable = null;
    
    /**
     * Check if Zstd native library is available
     * This method now throws an exception if Zstd is not available
     */
    public static boolean isZstdAvailable() {
        if (zstdAvailable != null) {
            return zstdAvailable;
        }
        
        try {
            // Try to load a simple Zstd operation
            Zstd.compress(new byte[0]);
            zstdAvailable = true;
            System.out.println("[ReplaySystem] Zstd compression library loaded successfully!");
            return true;
        } catch (UnsatisfiedLinkError | NoClassDefFoundError e) {
            // CRITICAL: Zstd is required, not optional
            throw new RuntimeException(
                "================================================\n" +
                "FATAL: Zstd native library failed to load!\n" +
                "This is a critical error - Zstd compression is required.\n" +
                "Error details: " + e.getMessage() + "\n" +
                "Please ensure:\n" +
                "1. You are using the correct JRE architecture (x64)\n" +
                "2. The native libraries are included in the JAR\n" +
                "3. No security manager is blocking native library loading\n" +
                "================================================",
                e
            );
        }
    }
    
    /**
     * Compress data using Zstd (required)
     */
    public static byte[] compress(byte[] data) throws IOException {
        return compressZstd(data);
    }
    
    /**
     * Decompress data using Zstd (required)
     */
    public static byte[] decompress(byte[] compressedData) throws IOException {
        return decompressZstd(compressedData);
    }
    
    /**
     * Create a Zstd output stream
     */
    public static OutputStream createCompressionOutputStream(OutputStream out) throws IOException {
        return createZstdOutputStream(out);
    }
    
    /**
     * Create a Zstd input stream
     */
    public static InputStream createDecompressionInputStream(InputStream in) throws IOException {
        return createZstdInputStream(in);
    }
    
    /**
     * Compress data using Zstd
     */
    public static byte[] compressZstd(byte[] data) throws IOException {
        return Zstd.compress(data, ZSTD_COMPRESSION_LEVEL);
    }
    
    /**
     * Decompress Zstd data
     */
    public static byte[] decompressZstd(byte[] compressedData) throws IOException {
        // Note: decompressedSize() is deprecated but getDecompressedSize() is not available in this version
        @SuppressWarnings("deprecation")
        long originalSize = Zstd.decompressedSize(compressedData);
        if (originalSize == 0) originalSize = 1024 * 1024; // Default to 1MB if size unknown
        
        byte[] decompressed = new byte[(int) originalSize];
        long size = Zstd.decompress(decompressed, compressedData);
        
        if (size != originalSize) {
            // Resize if actual size differs
            byte[] result = new byte[(int) size];
            System.arraycopy(decompressed, 0, result, 0, (int) size);
            return result;
        }
        
        return decompressed;
    }
    
    /**
     * Create a Zstd output stream with optimal parameters
     */
    public static ZstdOutputStream createZstdOutputStream(OutputStream out) throws IOException {
        ZstdOutputStream zstdOut = new ZstdOutputStream(out);
        zstdOut.setLevel(ZSTD_COMPRESSION_LEVEL);
        // Note: Window size is managed internally by Zstd-jni
        return zstdOut;
    }
    
    /**
     * Create a Zstd input stream
     */
    public static ZstdInputStream createZstdInputStream(InputStream in) throws IOException {
        return new ZstdInputStream(in);
    }
    
    /**
     * Compress data using Gzip (for backward compatibility)
     */
    public static byte[] compressGzip(byte[] data) throws IOException {
        ByteArrayOutputStream byteOut = new ByteArrayOutputStream();
        try (GZIPOutputStream gzipOut = new GZIPOutputStream(byteOut)) {
            gzipOut.write(data);
        }
        return byteOut.toByteArray();
    }
    
    /**
     * Decompress Gzip data
     */
    public static byte[] decompressGzip(byte[] compressedData) throws IOException {
        ByteArrayInputStream byteIn = new ByteArrayInputStream(compressedData);
        try (GZIPInputStream gzipIn = new GZIPInputStream(byteIn);
             ByteArrayOutputStream byteOut = new ByteArrayOutputStream()) {
            
            byte[] buffer = new byte[8192];
            int len;
            while ((len = gzipIn.read(buffer)) > 0) {
                byteOut.write(buffer, 0, len);
            }
            return byteOut.toByteArray();
        }
    }
    
    /**
     * Check if data is compressed with Zstd by checking magic number
     */
    public static boolean isZstdCompressed(byte[] data) {
        if (data.length < 4) return false;
        // Zstd magic number: 0xFD2FB528
        return (data[0] & 0xFF) == 0x28 && 
               (data[1] & 0xFF) == 0xB5 && 
               (data[2] & 0xFF) == 0x2F && 
               (data[3] & 0xFF) == 0xFD;
    }
    
    /**
     * Check if data is compressed with Gzip by checking magic number
     */
    public static boolean isGzipCompressed(byte[] data) {
        if (data.length < 2) return false;
        // Gzip magic number: 0x1F8B
        return (data[0] & 0xFF) == 0x1F && 
               (data[1] & 0xFF) == 0x8B;
    }
}
