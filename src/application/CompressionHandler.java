package application;
import javafx.application.Platform;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;

import application.HuffmanCoder.CompressionResult;


/**
 * Handles file compression operations.
 */
public class CompressionHandler {
    private final MainWindow mainWindow;

    public CompressionHandler(MainWindow mainWindow) {
        this.mainWindow = mainWindow;
    }

    public void handleCompress(Stage stage) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select File to Compress");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("All Files", "*.*"));

        File inputFile = chooser.showOpenDialog(stage);
        if (inputFile != null) {
            handleCompressFile(inputFile, stage);
        }
    }

    public void handleCompressFile(File inputFile, Stage stage) {
        if (!validateInputFile(inputFile))
            return;

        File outputFile = getOutputFile(inputFile, stage);
        if (outputFile == null)
            return;

        // Ensure .huf extension
        if (!outputFile.getName().endsWith(".huf")) {
            outputFile = new File(outputFile.getAbsolutePath() + ".huf");
        }

        startCompression(inputFile, outputFile);
    }

    private boolean validateInputFile(File inputFile) {
        if (!inputFile.exists()) {
            mainWindow.showError("File does not exist: " + inputFile.getName());
            return false;
        }
        if (!inputFile.canRead()) {
            mainWindow.showError("Cannot read file: " + inputFile.getName());
            return false;
        }
        if (inputFile.length() == 0) {
            mainWindow.showError("Cannot compress empty file: " + inputFile.getName());
            return false;
        }
        if (inputFile.getName().toLowerCase().endsWith(".huf")) {
            mainWindow.showError("Cannot compress .huf files - already Huffman compressed!\nUse Decompress instead.");
            return false;
        }
        return true;
    }

    private File getOutputFile(File inputFile, Stage stage) {
        String baseName = FileUtils.getBaseName(inputFile.getName());

        FileChooser saveChooser = new FileChooser();
        saveChooser.setTitle("Save Compressed File");
        saveChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Huffman Compressed", "*.huf"));
        saveChooser.setInitialFileName(baseName + ".huf");

        if (inputFile.getParentFile() != null) {
            saveChooser.setInitialDirectory(inputFile.getParentFile());
        }

        return saveChooser.showSaveDialog(stage);
    }

    /**
     * Runs compression on a background thread to keep UI responsive.
     */
    private void startCompression(File inputFile, File outputFile) {
        mainWindow.setStatus("Compressing...");

        mainWindow.appendLog("\nStarting compression...");
        mainWindow.appendLog("  Input:  " + inputFile.getAbsolutePath());
        mainWindow.appendLog("  Output: " + outputFile.getAbsolutePath());

        Thread compressThread = new Thread(() -> {
            try {
                HuffmanCoder coder = new HuffmanCoder();
                CompressionResult result = coder.compress(inputFile, outputFile);
                Platform.runLater(() -> onCompressionSuccess(result));
            } catch (IOException ex) {
                Platform.runLater(() -> onCompressionError(ex));
            }
        });

        compressThread.setDaemon(true); // Won't block app shutdown
        compressThread.start();
    }

    private void onCompressionSuccess(CompressionResult result) {
        DecimalFormat df = new DecimalFormat("#.##");

        mainWindow.appendLog("\nCompression complete!");
        mainWindow.appendLog(result.getSummary());
        mainWindow.setEncodingTable(result.getEncodingTable());
        mainWindow.setHeaderInfo(result.getHeader());

        mainWindow.setStatus("Compressed: " + df.format(result.getCompressionRatio()) + "% of original");

    }

    private void onCompressionError(IOException ex) {
        mainWindow.appendLog("\nError: " + ex.getMessage());
        mainWindow.setStatus("Compression failed");
        mainWindow.showError("Compression failed: " + ex.getMessage());
    }
}