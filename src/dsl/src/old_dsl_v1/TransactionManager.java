// /*
//  * The PomPP software including libraries and tools is developed by the
//  * PomPP (Power Management Framework for Post-Petascale Supercomputers)
//  * research project supported by the JST, CREST research program.
//  * The copyrights for code used under license from other parties are
//  * included in the corresponding files.
//  *
//  * Copyright (c) 2017-2024, The PomPP research team.
//  */

import java.io.*;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.logging.*;

/**
 * Transaction manager for DSL operations
 *
 * Provides backup/rollback capabilities for DSL operations to ensure
 * consistency in case of failures.
 *
 * @version 2.0
 * @since 2024-11-17
 */
public class TransactionManager {
    private static final Logger logger = Logger.getLogger(TransactionManager.class.getName());

    private String transactionId;
    private Map<String, String> backups = new HashMap<>();
    private boolean active = false;

    /**
     * Begin a new transaction
     *
     * @return Transaction ID
     */
    public String begin() {
        SimpleDateFormat df = new SimpleDateFormat("yyyyMMddHHmmssSSS");
        transactionId = "txn_" + df.format(new Date());
        active = true;
        logger.info("Transaction started: " + transactionId);
        return transactionId;
    }

    /**
     * Backup a file before modification
     *
     * @param filePath Path to file to backup
     * @throws IOException if backup fails
     */
    public void backupFile(String filePath) throws IOException {
        if (!active) {
            throw new IllegalStateException("No active transaction");
        }

        File file = new File(filePath);
        if (!file.exists()) {
            logger.fine("File doesn't exist, no backup needed: " + filePath);
            return;
        }

        // Create backup path
        String backupPath = PomppEnvironment.getBackupPath() + "/"
                          + file.getName() + "." + transactionId;

        // Copy file to backup
        Files.copy(file.toPath(), Paths.get(backupPath),
                  StandardCopyOption.REPLACE_EXISTING);

        backups.put(filePath, backupPath);
        logger.info("Backed up: " + filePath + " -> " + backupPath);
    }

    /**
     * Commit the transaction
     *
     * Clears backup information but keeps backup files for a period.
     */
    public void commit() {
        if (!active) {
            logger.warning("Attempted to commit inactive transaction");
            return;
        }

        logger.info("Transaction committed: " + transactionId);
        cleanOldBackups();
        backups.clear();
        active = false;
    }

    /**
     * Rollback the transaction
     *
     * Restores all backed up files to their original state.
     *
     * @throws IOException if rollback fails
     */
    public void rollback() throws IOException {
        if (!active) {
            logger.warning("Attempted to rollback inactive transaction");
            return;
        }

        logger.warning("Rolling back transaction: " + transactionId);

        List<String> failures = new ArrayList<>();

        for (Map.Entry<String, String> entry : backups.entrySet()) {
            String originalPath = entry.getKey();
            String backupPath = entry.getValue();

            try {
                // Restore from backup
                Files.copy(Paths.get(backupPath), Paths.get(originalPath),
                          StandardCopyOption.REPLACE_EXISTING);
                logger.info("Restored: " + backupPath + " -> " + originalPath);
            } catch (IOException e) {
                String msg = "Failed to restore " + originalPath + ": " + e.getMessage();
                logger.severe(msg);
                failures.add(msg);
            }
        }

        backups.clear();
        active = false;

        if (!failures.isEmpty()) {
            throw new IOException("Rollback partially failed:\n  " +
                                String.join("\n  ", failures));
        }

        logger.info("Transaction rolled back successfully: " + transactionId);
    }

    /**
     * Check if transaction is active
     *
     * @return true if transaction is active
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Get transaction ID
     *
     * @return transaction ID or null if no active transaction
     */
    public String getTransactionId() {
        return transactionId;
    }

    /**
     * Clean old backup files (older than 7 days)
     */
    private void cleanOldBackups() {
        try {
            File backupDir = new File(PomppEnvironment.getBackupPath());
            if (!backupDir.exists()) {
                return;
            }

            long cutoffTime = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L);
            File[] files = backupDir.listFiles();

            if (files == null) {
                return;
            }

            int deleted = 0;
            for (File file : files) {
                if (file.lastModified() < cutoffTime) {
                    if (file.delete()) {
                        deleted++;
                        logger.fine("Deleted old backup: " + file.getName());
                    }
                }
            }

            if (deleted > 0) {
                logger.info("Cleaned " + deleted + " old backup files");
            }
        } catch (Exception e) {
            logger.warning("Failed to clean old backups: " + e.getMessage());
        }
    }
}
