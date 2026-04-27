package application;
import java.io.*;
import java.nio.charset.StandardCharsets;

/**
 * Handles file compression and decompression using Huffman coding.
 * The .huf file format stores:
 * 1. A signature for format verification
 * 2. Metadata (original size, filename) for restoration
 * 3. Frequency table (to rebuild the same Huffman tree during decompression)
 * 4. The compressed bit stream
 */
public class HuffmanCoder {

    // Verification bytes to identify .huf files: Quick validation before
    // attempting to decompress.
    private static final byte[] SIGNATURE = { 'H', 'U', 'F', 'F' };

    public static class CompressionResult {
        private long originalSize;
        private long compressedSize;
        private String encodingTable;
        private String header;
        private float compressionRatio; // Percentage: (compressed/original) * 100
        private int uniqueBytes;

        public long getOriginalSize() {
            return originalSize;
        }

        public long getCompressedSize() {
            return compressedSize;
        }

        public String getEncodingTable() {
            return encodingTable;
        }

        public String getHeader() {
            return header;
        }

        public float getCompressionRatio() {
            return compressionRatio;
        }

        public int getUniqueBytes() {
            return uniqueBytes;
        }

        /**
         * Generates a formatted summary string for activity log display.
         * Calculates space saved as inverse of compression ratio.
         */
        public String getSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== COMPRESSION SUMMARY ===\n");
            sb.append(String.format("Original Size:     %d bytes\n", originalSize));
            sb.append(String.format("Compressed Size:   %d bytes\n", compressedSize));
            sb.append(String.format("Compression Ratio: %.2f%%\n", compressionRatio));
            sb.append(String.format("Space Saved:       %.2f%%\n", 100 - compressionRatio));
            sb.append(String.format("Unique Bytes:      %d\n", uniqueBytes));
            return sb.toString();
        }
    }

    /**
     * Encapsulates decompression operation results.
     * Includes success/failure status because decompression can fail in multiple ways
     * (corrupted file, invalid format) that need distinct handling.
     */
    public static class DecompressionResult {
        private long compressedSize;
        private long decompressedSize;
        private boolean success;
        private String message;
        private String originalFilename;
        private String encodingTable;

        public long getCompressedSize() {
            return compressedSize;
        }

        public long getDecompressedSize() {
            return decompressedSize;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        public String getOriginalFilename() {
            return originalFilename;
        }

        public String getEncodingTable() {
            return encodingTable;
        }

        public String getSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== DECOMPRESSION SUMMARY ===\n");
            sb.append(String.format("Compressed Size:   %d bytes\n", compressedSize));
            sb.append(String.format("Decompressed Size: %d bytes\n", decompressedSize));
            sb.append(String.format("Status:            %s\n", success ? "SUCCESS" : "FAILED"));
            if (originalFilename != null && !originalFilename.isEmpty()) {
                sb.append(String.format("Original Name:     %s\n", originalFilename));
            }
            return sb.toString();
        }
    }

    // ==================== COMPRESSION ====================

    /**
     * Compresses a file using Huffman coding and writes the result to output file.
     * 
     * The compression process:
     * 1. Read entire file into memory (simple approach, works for files < 2GB)
     * 2. Build Huffman tree by analyzing byte frequencies
     * 3. Generate variable-length bit codes from the tree
     * 4. Write header with metadata and frequency table
     * 5. Encode each byte using its Huffman code and write bit stream
     */
    public CompressionResult compress(File inputFile, File outputFile) throws IOException {
        CompressionResult result = new CompressionResult();

        // Read entire file
        byte[] data = readFile(inputFile);
        result.originalSize = data.length;

        // Empty files are a special case: no tree needed, just write minimal header
        if (data.length == 0) {
            return compressEmptyFile(outputFile, result);
        }

        // Build optimal code tree based on byte frequencies.
        // Frequent bytes get shorter codes, reducing total bits needed.
        HuffmanTree tree = new HuffmanTree();
        tree.buildTree(data);

        String[] encodingTable = tree.getEncodingTable();
        long[] frequencies = tree.getFrequencies();
        int uniqueBytes = countUniqueBytes(frequencies);
        result.uniqueBytes = uniqueBytes;

        // Store original filename so decompression can suggest it when saving.
        // UTF-8 encoding handles characters in filenames.
        String originalFilename = inputFile.getName();
        byte[] filenameBytes = inputFile.getName().getBytes(StandardCharsets.UTF_8);

        writeCompressedFile(outputFile, data, encodingTable, frequencies, uniqueBytes, filenameBytes);

        // Calculate statistics after writing to get accurate compressed size
        result.compressedSize = outputFile.length();
        result.compressionRatio = (result.compressedSize * 100.0f) / result.originalSize;
        result.encodingTable = tree.getEncodingTableString();
        result.header = generateHeaderInfo(uniqueBytes, result.originalSize, originalFilename,
                filenameBytes.length, frequencies, encodingTable);
        return result;
    }

    /**
     * Generates human-readable header info for display in UI.
     */
    private String generateHeaderInfo(int uniqueBytes, long originalSize, String originalFilename,
            int filenameLength, long[] frequencies, String[] encodingTable) {
        // Calculate derived values that will be written to file
        long totalBits = calculateTotalBits(frequencies, encodingTable);
        
        // Padding ensures compressed data ends on byte boundary.
        // If total bits = 13, we need 3 padding bits to reach 16 (2 bytes).
        int paddingBits = (int) ((8 - (totalBits % 8)) % 8);
        
        // Frequency table stores: 1 byte (value) + 8 bytes (long frequency) per unique byte
        int freqTableSize = uniqueBytes * 9;
        
        // Total header: signature(4) + originalSize(8) + filenameLen(2) + filename + 
        //               uniqueCount(4) + freqTable + paddingBits(1)
        int headerSize = 4 + 8 + 2 + filenameLength + 4 + freqTableSize + 1;

        // Extract file extension for display - helps verify correct file association
        String extension = "(none)";
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        }

        // Build formatted display string with box-drawing characters
        StringBuilder sb = new StringBuilder();
        sb.append("┌───────────────────────────────────────────┐\n");
        sb.append("│           .HUF FILE HEADER                │\n");
        sb.append("├───────────────────────────────────────────┤\n");
        sb.append(String.format("│ Signature:       %-24s │%n", "HUFF (4 bytes)"));
        sb.append(String.format("│ Original Size:   %-18d bytes │%n", originalSize));
        sb.append(String.format("│ Filename Len:    %-18d bytes │%n", filenameLength));
        sb.append(String.format("│ Original Name:   %-24s │%n", truncate(originalFilename, 24)));
        sb.append(String.format("│ File Extension:  %-24s │%n", extension));
        sb.append(String.format("│ Unique Bytes:    %-24d │%n", uniqueBytes));
        sb.append(String.format("│ Freq Table Size: %-18d bytes │%n", freqTableSize));
        sb.append(String.format("│ Padding Bits:    %-24d │%n", paddingBits));
        sb.append("├───────────────────────────────────────────┤\n");
        sb.append(String.format("│ Total Header:    %-18d bytes │%n", headerSize));
        sb.append("└───────────────────────────────────────────┘");
        return sb.toString();
    }

    /**
     * Truncates string to fit display width, adding ellipsis if needed.
     * Prevents long filenames from breaking the formatted header display.
     */
    private String truncate(String s, int maxLen) {
        if (s == null)
            return "N/A";
        return s.length() <= maxLen ? s : s.substring(0, maxLen - 3) + "...";
    }

    /**
     * Handles the edge case of compressing an empty file.
     * Writing minimal valid .huf header with zero-length.
     */
    private CompressionResult compressEmptyFile(File outputFile, CompressionResult result) throws IOException {
        try (DataOutputStream dos = new DataOutputStream(new FileOutputStream(outputFile))) {
            dos.write(SIGNATURE);   // Format identifier
            dos.writeLong(0);       // Original size = 0
            dos.writeShort(0);      // No filename stored
            dos.writeInt(0);        // No unique bytes
            dos.writeByte(0);       // No padding needed
        }
        result.compressedSize = outputFile.length();
        result.compressionRatio = 0;
        result.encodingTable = "(empty file)";
        return result;
    }

    /**
     * Writes the complete .huf file with header and compressed data.
     * 
     * File format (in order):
     * - SIGNATURE (4 bytes): "HUFF" Verification bytes for format identification
     * - Original size (8 bytes): Needed to know when to stop decompressing
     * - Filename length (2 bytes): Supports filenames up to 65KB (plenty for any OS)
     * - Filename (variable): Original filename for restoration suggestion
     * - Unique byte count (4 bytes): Number of frequency table entries
     * - Frequency table (9 bytes each): Byte value + frequency for tree reconstruction
     * - Padding bits (1 byte): How many trailing bits to ignore in last byte
     * - Compressed data (variable): The actual Huffman-encoded bit stream
     */
    private void writeCompressedFile(File outputFile, byte[] data, String[] encodingTable,
            long[] frequencies, int uniqueBytes, byte[] filenameBytes) throws IOException {

        try (DataOutputStream dos = new DataOutputStream(
                new BufferedOutputStream(new FileOutputStream(outputFile)))) {

            // HEADER SECTION 
            dos.write(SIGNATURE);                  // Verification bytes
            dos.writeLong(data.length);            // Decompression termination condition
            dos.writeShort(filenameBytes.length);  // Variable-length filename support
            dos.write(filenameBytes);              // Original filename for restoration
            dos.writeInt(uniqueBytes);             // Frequency table entry count

            // FREQUENCY TABLE
            // Only store bytes that actually appear in the file
            // A file using only ASCII letters stores ~52 entries, not 256.
            for (int i = 0; i < 256; i++) {
                if (frequencies[i] > 0) {
                    dos.writeByte(i);              // The byte value (0-255)
                    dos.writeLong(frequencies[i]); // How many times it appears
                }
            }

            // Huffman codes have variable bit lengths, so total bits rarely aligns
            // to byte boundary. We track padding so we can ignore filler bits.
            long totalBits = calculateTotalBits(frequencies, encodingTable);
            int paddingBits = (int) ((8 - (totalBits % 8)) % 8);
            dos.writeByte(paddingBits);

            // BitStream handles accumulating bits into bytes for writing.
            // Each input byte is replaced by its variable-length Huffman code.
            try (BitStream.Output bos = new BitStream.Output(dos)) {
                for (byte b : data) {
                    // Mask with 0xFF to treat byte as unsigned (0-255) for array index
                    bos.writeBits(encodingTable[b & 0xFF]);
                }
                bos.flush(); // Write any remaining buffered bits with padding
            }
        }
    }

    // ==================== DECOMPRESSION ====================

    /**
     * Decompresses a .huf file and restores the original content.
     * 
     * The process mirrors compression:
     * 1. Verify file signature to catch wrong file types early
     * 2. Read header to get original size and filename
     * 3. Read frequency table and rebuild identical Huffman tree
     * 4. Decode bit stream by traversing tree until original size reached
     */
    public DecompressionResult decompress(File inputFile, File outputFile) throws IOException {
        DecompressionResult result = new DecompressionResult();
        result.compressedSize = inputFile.length();

        try (DataInputStream dis = new DataInputStream(
                new BufferedInputStream(new FileInputStream(inputFile)))) {

            // VERIFY SIGNATURE
            byte[] sig = new byte[4];
            dis.readFully(sig);
            if (!verifySignature(sig)) {
                result.success = false;
                result.message = "Invalid file format: not a .huf file";
                return result;
            }

            // READ HEADER 
            // Original size tells us exactly when to stop decoding
            long originalSize = dis.readLong();
            result.decompressedSize = originalSize;

            // Restore original filename if stored
            int filenameLength = dis.readUnsignedShort();
            if (filenameLength > 0) {
                byte[] filenameBytes = new byte[filenameLength];
                dis.readFully(filenameBytes);
                result.originalFilename = new String(filenameBytes, StandardCharsets.UTF_8);
            }

            // Empty file special case: just create empty output file
            if (originalSize == 0) {
                try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                    // Nothing to write - file created empty
                }
                result.success = true;
                result.message = "Successfully decompressed empty file";
                result.encodingTable = "(empty file)";
                return result;
            }

            int uniqueBytes = dis.readInt();
            if (uniqueBytes < 0 || uniqueBytes > 256) {
                result.success = false;
                result.message = "Invalid unique bytes count: " + uniqueBytes;
                return result;
            }

            long[] frequencies = new long[256];
            for (int i = 0; i < uniqueBytes; i++) {
                int byteValue = dis.readUnsignedByte();
                long freq = dis.readLong();
                frequencies[byteValue] = freq;
            }

            // Padding bits value not needed for decompression: we use originalSize
            // to know when to stop. Read it anyway to advance stream position.
            dis.readUnsignedByte();

            HuffmanTree tree = new HuffmanTree();
            tree.buildTreeFromFrequencies(frequencies);
            HuffmanTree.Node root = tree.getRoot();

            if (root == null) {
                result.success = false;
                result.message = "Failed to rebuild Huffman tree";
                return result;
            }

            // Store encoding table for UI display
            result.encodingTable = tree.getEncodingTableString();
            decompressData(dis, outputFile, root, originalSize, result);

        } catch (EOFException e) {
            // File ended unexpectedly
            result.success = false;
            result.message = "Unexpected end of file - file may be corrupted";
        }

        return result;
    }

    /**
     * Decodes the Huffman-encoded bit stream back to original bytes.
     * 
     * Decoding works by traversing the Huffman tree:
     * - Start at root
     * - Read one bit: 0 = go left, 1 = go right
     * - At leaf node: output that byte value, restart at root
     * - Repeat until originalSize bytes written
     */
    private void decompressData(DataInputStream dis, File outputFile, HuffmanTree.Node root,
            long originalSize, DecompressionResult result) throws IOException {

        try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(outputFile))) {
            BitStream.Input bis = new BitStream.Input(dis);
            long bytesWritten = 0;
            HuffmanTree.Node current = root;

            // Decode until we've written exactly originalSize bytes.
            // Handling padding bits automatically we stop when done,
            // ignoring any extra bits in the last byte.
            while (bytesWritten < originalSize) {
                int bit = bis.readBit();
                if (bit == -1)
                    break;

                // Special case: single unique byte in file means tree is just one leaf.
                // Every bit (regardless of value) produces that same byte.
                if (root.isLeaf()) {
                    bos.write(root.getByteValue());
                    bytesWritten++;
                    continue;
                }

                // Normal case: traverse tree based on bit value
                current = (bit == 0) ? current.getLeft() : current.getRight();

                // Null child means we went off the tree: file is corrupted
                if (current == null) {
                    result.success = false;
                    result.message = "Corrupted file: invalid tree navigation";
                    return;
                }

                // Leaf reached: output the decoded byte and restart at root
                if (current.isLeaf()) {
                    bos.write(current.getByteValue());
                    bytesWritten++;
                    current = root; // Reset for next byte
                }
            }

            // Verify we got exactly the expected number of bytes
            if (bytesWritten != originalSize) {
                result.success = false;
                result.message = "Expected " + originalSize + " bytes, got " + bytesWritten;
                return;
            }
        }

        result.success = true;
        result.message = "Successfully decompressed " + originalSize + " bytes";
    }

    // ==================== VALIDATION ====================

    /**
     * Checks if bytes match the expected "HUFF" verification signature.
     */
    private static boolean verifySignature(byte[] bytes) {
        return bytes != null && bytes.length == 4
                && bytes[0] == 'H' && bytes[1] == 'U' && bytes[2] == 'F' && bytes[3] == 'F';
    }

    /**
     * Validates if a file is a valid .huf file without fully decompressing it.
     * return null if valid, error message string if invalid
     */
    public static String validateHufFile(File file) {
        try (DataInputStream dis = new DataInputStream(new FileInputStream(file))) {
            byte[] sig = new byte[4];
            if (dis.read(sig) != 4) {
                return "File too small to be a valid .huf file";
            }
            if (!verifySignature(sig)) {
                return "Invalid signature - not a .huf file";
            }
            return null; // Valid
        } catch (IOException e) {
            return "Cannot read file: " + e.getMessage();
        }
    }

    /**
     * Extracts the original filename stored in a .huf file header.
     * 
     * return Original filename, or null if not found or on error
     */
    public static String getOriginalFilename(File file) {
        try (DataInputStream dis = new DataInputStream(new FileInputStream(file))) {
            dis.skipBytes(4);  // Skip signature
            dis.readLong();    // Skip original size
            int len = dis.readUnsignedShort();
            // Check filename length (< 1000 chars)
            if (len > 0 && len < 1000) {
                byte[] bytes = new byte[len];
                dis.readFully(bytes);
                return new String(bytes, StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
        }
        return null;
    }

    // ==================== HELPERS ====================

    /**
     * Reads entire file into byte array.
     */
    private byte[] readFile(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            int totalRead = 0;
            while (totalRead < data.length) {
                int read = fis.read(data, totalRead, data.length - totalRead);
                if (read == -1)
                    throw new IOException("Could not read entire file");
                totalRead += read;
            }
            return data;
        }
    }

    /**
     * Counts how many distinct byte values appear in the file.
     * Determines the size of the frequency table in the .huf header.
     * Range is 0-256 (0 for empty file, 256 if all possible bytes appear).
     */
    private int countUniqueBytes(long[] frequencies) {
        int count = 0;
        for (long f : frequencies) {
            if (f > 0)
                count++;
        }
        return count;
    }

    /**
     * Calculates total bits needed for compressed data.
     * Used to determine padding bits needed to reach byte boundary.
     */
    private long calculateTotalBits(long[] frequencies, String[] encodingTable) {
        long total = 0;
        for (int i = 0; i < 256; i++) {
            if (frequencies[i] > 0 && encodingTable[i] != null) {
                total += frequencies[i] * encodingTable[i].length();
            }
        }
        return total;
    }
}