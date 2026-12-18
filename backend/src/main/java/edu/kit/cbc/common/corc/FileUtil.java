package edu.kit.cbc.common.corc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class FileUtil {

    private FileUtil() {

    }

    public static void deleteDirectory(Path directory) throws IOException {
        Files.list(directory).forEach(elem -> {
            try {
                if (Files.isDirectory(elem)) {
                    deleteDirectory(elem);

                } else {
                    Files.delete(elem);
                }
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
        Files.delete(directory);
    }
    
    public static Path createUniqueNumberedFile(Path directory, String baseName, String extension, List<Path> illegalPaths) {
        int currentProofNumber = 0;
        Path filePath = directory.resolve("%s_%d%s".formatted(baseName, currentProofNumber, extension));
        
        while (isIllegalFile(filePath, illegalPaths)) {
            currentProofNumber++;
            filePath = directory.resolve("%s_%d%s".formatted(baseName, currentProofNumber, extension));
        }
        
        return filePath;
    }
    
    private static boolean isIllegalFile(Path file, List<Path> illegalPaths) {
        return Files.exists(file) || illegalPaths.stream().map(Path::getFileName)
            .anyMatch(name -> name.equals(file.getFileName()));
    }
}
