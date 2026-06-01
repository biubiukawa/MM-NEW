package me.jumper251.replay.utils;

import me.jumper251.replay.replaysystem.data.ReplayData;

import java.io.*;
import java.util.HashMap;

/**
 * Benchmark utility to compare Gzip vs Zstd compression performance
 */
public class CompressionBenchmark {
    
    public static void main(String[] args) {
        System.out.println("=== Compression Benchmark ===");
        
        // Create test data
        ReplayData testData = createTestData();
        byte[] serializedData = serializeData(testData);
        System.out.println("Original data size: " + formatBytes(serializedData.length));
        
        // Benchmark Gzip
        benchmarkGzip(serializedData);
        
        // Benchmark Zstd
        benchmarkZstd(serializedData);
    }
    
    private static void benchmarkGzip(byte[] data) {
        System.out.println("\n--- Gzip Compression ---");
        
        long startTime = System.nanoTime();
        byte[] compressed;
        try {
            compressed = CompressionUtils.compressGzip(data);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        long compressTime = System.nanoTime() - startTime;
        
        startTime = System.nanoTime();
        byte[] decompressed;
        try {
            decompressed = CompressionUtils.decompressGzip(compressed);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        long decompressTime = System.nanoTime() - startTime;
        
        System.out.println("Compressed size: " + formatBytes(compressed.length));
        System.out.println("Compression ratio: " + String.format("%.2f%%", (1.0 - (double)compressed.length / data.length) * 100));
        System.out.println("Compression time: " + (compressTime / 1_000_000) + " ms");
        System.out.println("Decompression time: " + (decompressTime / 1_000_000) + " ms");
        System.out.println("Data integrity: " + (java.util.Arrays.equals(data, decompressed) ? "PASS" : "FAIL"));
    }
    
    private static void benchmarkZstd(byte[] data) {
        System.out.println("\n--- Zstd Compression ---");
        
        long startTime = System.nanoTime();
        byte[] compressed;
        try {
            compressed = CompressionUtils.compressZstd(data);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        long compressTime = System.nanoTime() - startTime;
        
        startTime = System.nanoTime();
        byte[] decompressed;
        try {
            decompressed = CompressionUtils.decompressZstd(compressed);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        long decompressTime = System.nanoTime() - startTime;
        
        System.out.println("Compressed size: " + formatBytes(compressed.length));
        System.out.println("Compression ratio: " + String.format("%.2f%%", (1.0 - (double)compressed.length / data.length) * 100));
        System.out.println("Compression time: " + (compressTime / 1_000_000) + " ms");
        System.out.println("Decompression time: " + (decompressTime / 1_000_000) + " ms");
        System.out.println("Data integrity: " + (java.util.Arrays.equals(data, decompressed) ? "PASS" : "FAIL"));
    }
    
    private static ReplayData createTestData() {
        ReplayData data = new ReplayData();
        data.setDuration(3600); // 1 hour
        data.setCreator("TestPlayer");
        // Note: ReplayQuality is set internally from ConfigManager
        
        // Simulate some action data
        HashMap<Integer, java.util.List<me.jumper251.replay.replaysystem.data.ActionData>> actions = new HashMap<>();
        for (int i = 0; i < 1000; i++) {
            java.util.List<me.jumper251.replay.replaysystem.data.ActionData> frameActions = new java.util.ArrayList<>();
            // Add some dummy actions
            for (int j = 0; j < 10; j++) {
                // Create a simple MovingData as test data
                me.jumper251.replay.replaysystem.data.types.MovingData movingData = 
                    new me.jumper251.replay.replaysystem.data.types.MovingData(
                        0.0, 0.0, 0.0, 0.0f, 0.0f // x, y, z, pitch, yaw
                    );
                me.jumper251.replay.replaysystem.data.ActionData action = 
                    new me.jumper251.replay.replaysystem.data.ActionData(
                        i, 
                        me.jumper251.replay.replaysystem.data.ActionType.PACKET, 
                        "TestPlayer" + j, 
                        movingData
                    );
                frameActions.add(action);
            }
            actions.put(i, frameActions);
        }
        data.getActions().putAll(actions);
        
        return data;
    }
    
    private static byte[] serializeData(ReplayData data) {
        try (ByteArrayOutputStream byteOut = new ByteArrayOutputStream();
             ObjectOutputStream objectOut = new ObjectOutputStream(byteOut)) {
            objectOut.writeObject(data);
            objectOut.flush();
            return byteOut.toByteArray();
        } catch (IOException e) {
            e.printStackTrace();
            return new byte[0];
        }
    }
    
    private static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.2f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
        return String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }
}
