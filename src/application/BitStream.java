package application;
import java.io.*;

/**
 * Bit-level operations for Huffman coding.
 * so we are able to buffer bits and read/write them individually.
 */
public class BitStream {

    /**
     * Writes individual bits to an output stream.
     * Buffers bits until a full byte is accumulated, then writes it.
     */
    public static class Output implements Closeable {
        private OutputStream out;
        private int currentByte; // Buffer for accumulating bits
        private int bitCount; // Number of bits currently in buffer (0-7)

        public Output(OutputStream out) {
            this.out = out;
            this.currentByte = 0;
            this.bitCount = 0;
        }

        /**
         * Writes a single bit to the stream.
         * Bits are buffered and written as complete bytes.
         */
        public void writeBit(int bit) throws IOException {
            // Shift existing bits left and add new bit at rightmost position
            currentByte = (currentByte << 1) | (bit & 1);
            bitCount++;

            // Write byte when buffer is full, then reset
            if (bitCount == 8) {
                out.write(currentByte);
                currentByte = 0;
                bitCount = 0;
            }
        }

        /**
         * Writes a string of bits (e.g., "1010") to the stream.
         * Used for Huffman codes stored as strings.
         */
        public void writeBits(String bits) throws IOException {
            for (int i = 0; i < bits.length(); i++) {
                writeBit(bits.charAt(i) == '1' ? 1 : 0);
            }
        }

        /**
         * Flushes remaining bits by padding with zeros.
         * Must be called before closing to ensure all data is written.
         */
        public void flush() throws IOException {
            if (bitCount > 0) {
                // Pad remaining bits with zeros to complete the byte
                currentByte <<= (8 - bitCount);
                out.write(currentByte);
                currentByte = 0;
                bitCount = 0;
            }
            out.flush();
        }

        @Override
        public void close() throws IOException {
            flush();
            out.close();
        }
    }

    /**
     * Reads individual bits from an input stream.
     * Reads bytes and returns them one bit at a time.
     */
    public static class Input implements Closeable {
        private InputStream in;
        private int currentByte; // Current byte being read from
        private int bitPosition; // Next bit position to read (0-7), 8 means need new byte

        public Input(InputStream in) {
            this.in = in;
            this.currentByte = 0;
            this.bitPosition = 8; // Triggers reading first byte on first readBit()
        }

        /**
         * Reads a single bit from the stream.
         * returns 0 or 1, or -1 if its end of stream
         */
        public int readBit() throws IOException {
            // Read new byte
            if (bitPosition == 8) {
                currentByte = in.read();
                if (currentByte == -1) {
                    return -1;
                }
                bitPosition = 0;
            }

            // Extract bit from MSB to LSB order (matching write order)
            int bit = (currentByte >> (7 - bitPosition)) & 1;
            bitPosition++;
            return bit;
        }

        @Override
        public void close() throws IOException {
            in.close();
        }
    }
}