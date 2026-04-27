package application;
import javafx.application.Platform;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;

import application.HuffmanCoder.DecompressionResult;



/**
 * Handles file decompression operations.
 */
public class DecompressionHandler {
    private final MainWindow mainWindow;

    public DecompressionHandler(MainWindow mainWindow) {
        this.mainWindow = mainWindow;
    }

    public void handleDecompress(Stage stage) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select .huf File to Decompress");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Huffman Compressed", "*.huf"));

        File inputFile = chooser.showOpenDialog(stage);
        if (inputFile != null) {
            handleDecompressFile(inputFile, stage);
        }
    }

    public void handleDecompressFile(File inputFile, Stage stage) {
        if (!validateInputFile(inputFile))
            return;

        File outputFile = getOutputFile(inputFile, stage);
        if (outputFile == null)
            return;

        startDecompression(inputFile, outputFile);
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
        if (!inputFile.getName().endsWith(".huf")) {
            mainWindow.showError("Invalid file type! Only .huf files can be decompressed.");
            return false;
        }
        if (inputFile.length() < 20) {
            mainWindow.showError("Invalid or corrupted .huf file: File is too small");
            return false;
        }

        // Validate file structure before attempting decompression
        String validationResult = HuffmanCoder.validateHufFile(inputFile);
        if (validationResult != null) {
            mainWindow.showError("Invalid .huf file: " + validationResult);
            return false;
        }

        return true;
    }

    /**
     * Original filename from .huf header, falls back to stripping .huf
     * extension.
     */
    private File getOutputFile(File inputFile, Stage stage) {
        String suggestedName = HuffmanCoder.getOriginalFilename(inputFile);
        if (suggestedName == null || suggestedName.isEmpty()) {
            suggestedName = inputFile.getName();
            if (suggestedName.endsWith(".huf")) {
                suggestedName = suggestedName.substring(0, suggestedName.length() - 4);
            }
        }

        FileChooser saveChooser = new FileChooser();
        saveChooser.setTitle("Save Decompressed File");
        saveChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("All Files", "*.*"));
        saveChooser.setInitialFileName(suggestedName);

        if (inputFile.getParentFile() != null) {
            saveChooser.setInitialDirectory(inputFile.getParentFile());
        }

        return saveChooser.showSaveDialog(stage);
    }

    /**
     * Runs decompression on a background thread to keep UI responsive.
     */
    private void startDecompression(File inputFile, File outputFile) {
        mainWindow.setStatus("Decompressing...");

        mainWindow.appendLog("\nStarting decompression...");
        mainWindow.appendLog("  Input:  " + inputFile.getAbsolutePath());
        mainWindow.appendLog("  Output: " + outputFile.getAbsolutePath());

        Thread decompressThread = new Thread(() -> {
            try {
                HuffmanCoder coder = new HuffmanCoder();
                DecompressionResult result = coder.decompress(inputFile, outputFile);
                Platform.runLater(() -> onDecompressionComplete(result));
            } catch (IOException ex) {
                Platform.runLater(() -> onDecompressionError(ex));
            }
        });

        decompressThread.setDaemon(true);
        decompressThread.start();
    }

    private void onDecompressionComplete(DecompressionResult result) {
        if (result.isSuccess()) {
            mainWindow.appendLog("\nDecompression complete!");
            mainWindow.appendLog(result.getSummary());
            mainWindow.setStatus("Decompression successful");
        } else {
            mainWindow.appendLog("\nDecompression failed: " + result.getMessage());
            mainWindow.setStatus("Decompression failed");
            mainWindow.showError(result.getMessage());
        }

    }

    private void onDecompressionError(IOException ex) {
        mainWindow.appendLog("\nError: " + ex.getMessage());
        mainWindow.setStatus("Decompression failed");
        mainWindow.showError("Decompression failed: " + ex.getMessage());
    }
}