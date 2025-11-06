package com.mailindra.util;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A utility class to generate a large CSV file with user data.
 * The format of each line is: username,email,age
 */
public class UserCsvGenerator {

    /**
     * Generates a CSV file with the specified number of user records.
     *
     * @param filePath  The path of the output CSV file.
     * @param lineCount The number of lines (records) to generate.
     * @throws IOException if an I/O error occurs writing to the file.
     */
    public static void generate(String filePath, int lineCount) throws IOException {
        System.out.println("Starting generation of " + lineCount + " records into file: " + filePath);
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filePath))) {
            for (int i = 1; i <= lineCount; i++) {
                String username = "User " + i;
                String email = "user" + i + "@example.com";
                // Generate a random age between 18 and 70 for variety
                int age = ThreadLocalRandom.current().nextInt(18, 71);

                writer.write(username + "," + email + "," + age);
                writer.newLine();

                // Print progress for large files
                if (i % 100_000 == 0) {
                    System.out.println("... generated " + i + " lines ...");
                }
            }
        }
        System.out.println("Successfully generated " + lineCount + " lines in " + filePath);
    }

    /**
     * Main method to run the generator from the command line.
     *
     * @param args Command line arguments:
     *             args[0] - The path for the output file (e.g., "users-1m.csv").
     *             args[1] - The number of lines to generate (e.g., "1000000").
     */
    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("Usage: java com.mailindra.util.UserCsvGenerator <output_file_path> <line_count>");
            System.exit(1);
        }

        String filePath = args[0];
        int lineCount;
        try {
            lineCount = Integer.parseInt(args[1]);
            if (lineCount <= 0) {
                System.err.println("Error: <line_count> must be a positive integer.");
                System.exit(1);
                return;
            }
        } catch (NumberFormatException e) {
            System.err.println("Error: <line_count> must be a valid integer.");
            System.exit(1);
            return;
        }

        try {
            generate(filePath, lineCount);
        } catch (IOException e) {
            System.err.println("Error writing to file: " + e.getMessage());
            e.printStackTrace(System.err);
            System.exit(1);
        }
    }
}
