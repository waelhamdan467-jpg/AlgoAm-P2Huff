package application;

/**
 * Implements a Huffman tree for optimal encoding.
 * 
 * Huffman coding assigns shorter bit codes to more frequent bytes,
 * achieving compression by using fewer bits overall. The tree structure
 * ensures no code is a prefix of another, which enables unambiguous decoding.
 */
public class HuffmanTree {

    /**
     * Node in the Huffman tree.
     * Leaf nodes store byte values; internal nodes combine child frequencies.
     */
    public static class Node implements Comparable<Node> {
        private int byteValue; // Byte value (-1 for internal nodes)
        private long frequency; // Count (leaves) or sum of children (internal)
        private Node left;
        private Node right;

        // Leaf node: stores actual byte value
        public Node(int byteValue, long frequency) {
            this.byteValue = byteValue;
            this.frequency = frequency;
        }

        // Internal node: combines two subtrees
        public Node(long frequency, Node left, Node right) {
            this.byteValue = -1;
            this.frequency = frequency;
            this.left = left;
            this.right = right;
        }

        public boolean isLeaf() {
            return left == null && right == null;
        }

        public int getByteValue() {
            return byteValue;
        }

        public long getFrequency() {
            return frequency;
        }

        public Node getLeft() {
            return left;
        }

        public Node getRight() {
            return right;
        }

        @Override
        public int compareTo(Node other) {
            // Frequency (min-heap ensures optimal code lengths)
            int cmp = Long.compare(this.frequency, other.frequency);
            // Byte value (ensures tree for same frequencies)
            return cmp != 0 ? cmp : Integer.compare(this.byteValue, other.byteValue);
        }
    }

    private Node root;
    private String[] encodingTable;
    private long[] frequencies;

    public HuffmanTree() {
        this.encodingTable = new String[256];
        this.frequencies = new long[256];
    }

    /**
     * Builds tree from raw data by counting byte frequencies.
     */
    public void buildTree(byte[] data) {
        frequencies = new long[256];
        for (byte b : data) {
            frequencies[b & 0xFF]++;
        }
        buildFromFrequencies();
    }

    /**
     * Builds tree from pre-computed frequencies.
     * Used during decompression to reconstruct identical tree.
     */
    public void buildTreeFromFrequencies(long[] frequencies) {
        this.frequencies = frequencies;
        buildFromFrequencies();
    }

    /**
     * Constructs optimal Huffman tree using greedy algorithm:
     * 1. Create leaf for each byte with frequency > 0
     * 2. Repeatedly combine two lowest-frequency nodes
     * 3. Final node is root of optimal code tree
     */
    private void buildFromFrequencies() {
        PriorityQueue<Node> pq = new PriorityQueue<>();

        // Create leaf nodes only for bytes that appear
        for (int i = 0; i < 256; i++) {
            if (frequencies[i] > 0) {
                pq.add(new Node(i, frequencies[i]));
            }
        }

        if (pq.size() == 0) {
            root = null;
            return;
        }

        // Single byte needs a dummy parent (code must have at least one bit)
        if (pq.size() == 1) {
            Node single = pq.poll();
            root = new Node(single.getFrequency(), single, null);
        } else {
            // Always combine two least frequent nodes
            while (pq.size() > 1) {
                Node left = pq.poll();
                Node right = pq.poll();
                pq.add(new Node(left.getFrequency() + right.getFrequency(), left, right));
            }
            root = pq.poll();
        }

        generateEncodingTable();
    }

    /**
     * Generates binary codes by tree traversal.
     * Left edge = 0, Right edge = 1.
     * Leaf depth = code length (frequent bytes get shorter codes).
     */
    private void generateEncodingTable() {
        encodingTable = new String[256];
        if (root != null) {
            generateCodes(root, "");
        }
    }

    private void generateCodes(Node node, String code) {
        if (node == null)
            return;

        if (node.isLeaf()) {
            // Single-node tree needs at least one bit
            encodingTable[node.getByteValue()] = code.isEmpty() ? "0" : code;
            return;
        }
        generateCodes(node.getLeft(), code + "0");
        generateCodes(node.getRight(), code + "1");
    }

    public Node getRoot() {
        return root;
    }

    public String[] getEncodingTable() {
        return encodingTable;
    }

    public long[] getFrequencies() {
        return frequencies;
    }

    /**
     * Returns formatted encoding table for display.
     */
    public String getEncodingTableString() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== HUFFMAN ENCODING TABLE ===\n");
        sb.append("Byte   | Char | Frequency | Code\n");
        sb.append("-------+------+-----------+--------------------\n");

        for (int i = 0; i < 256; i++) {
            if (encodingTable[i] != null) {
                String byteStr = String.format("0x%02X", i);
                String charStr = formatChar(i);
                sb.append(String.format("%-6s | %-4s | %-9d | %s\n",
                        byteStr, charStr, frequencies[i], encodingTable[i]));
            }
        }
        return sb.toString();
    }

    private String formatChar(int i) {
        if (i >= 32 && i < 127)
            return "'" + (char) i + "'";
        if (i == 10)
            return "'\\n'";
        if (i == 13)
            return "'\\r'";
        if (i == 9)
            return "'\\t'";
        return "N/A";
    }
}