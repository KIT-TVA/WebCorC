package edu.kit.cbc.editor;

import edu.kit.cbc.common.corc.FileUtil;
import edu.kit.cbc.common.corc.cbcmodel.CbCFormula;
import edu.kit.cbc.common.corc.proof.PredicateKeyGenerator;
import edu.kit.cbc.common.corc.proof.ProofContext;
import edu.kit.cbc.projects.files.controller.FilesController;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import lombok.Getter;

public class VerificationJob extends Thread {

    private static final String LOGGER_FORMAT = "%s %s\n";

    @Getter private String log;
    @Getter private boolean hasResult = false;
    private final HashSet<Function<String, Boolean>> listeners;

    private final ProofContext.ProofContextBuilder context;
    private final PredicateKeyGenerator predicateKeyGenerator;
    private final Optional<String> projectId;
    @Getter private final CbCFormula formula;
    private final FilesController filesController;
    private final Runnable onFinished;

    private static final Logger LOGGER = Logger.getGlobal();

    VerificationJob(Optional<String> projectId, CbCFormula formula, FilesController filesController, Runnable onFinished) throws IOException {
        log = "";
        listeners = new HashSet<Function<String, Boolean>>();
        this.projectId = projectId;
        this.formula = formula;
        this.filesController = filesController;
        this.onFinished = onFinished;
        this.predicateKeyGenerator = new PredicateKeyGenerator(this.formula.getPredicates());

        Path proofFolder = Files.createTempDirectory(projectId.isPresent() ? "proof_" + projectId.get() : "proof");

        context = ProofContext.builder()
            .cbCFormula(formula)
            .proofFolder(proofFolder)
            .includeFiles(new ArrayList<>())
            .javaSrcFiles(new ArrayList<>())
            .javaSrcDirectories(new ArrayList<>())
            .existingProofFiles(new ArrayList<>())
            .logger((msg) -> log(msg));

        if (projectId.isPresent()) {
            List<Path> includeFiles = new ArrayList<>(
                filesController.retrieveFiles(projectId.get(), ".key", "include")
            );
            List<Path> javaSrcFiles = filesController.retrieveFiles(projectId.get(), ".java", "javaSrc");
            List<Path> existingKeyFiles = filesController.retrieveFiles(projectId.get(), ".key", "proofs");
            includeFiles.add(this.predicateKeyGenerator.generateKeyPredicatesFile(existingKeyFiles));
            //TODO: remove then generatedPreicates.key does not get send from frontend
            includeFiles = includeFiles.stream().filter(it ->
                !it.endsWith("generatedPredicates.key")
            ).toList();
            List<Path> javaSrcDirectories = filesController.retrieveFileFolders(projectId.get(), ".java", "");

            LOGGER.info("Included KeY-Files: " + includeFiles);
            LOGGER.info("Included Java-Files: " + javaSrcFiles);
            LOGGER.info("Included Java-File-Directories: " + javaSrcDirectories);
            LOGGER.info("Existing Proof-Files: " + existingKeyFiles);
            context.includeFiles(includeFiles);
            context.javaSrcFiles(javaSrcFiles);
            context.existingProofFiles(existingKeyFiles);
            context.javaSrcDirectories(javaSrcDirectories);
        }
        log("verification initialized");
    }

    public void run() {
        log("verification started");
        boolean proven = this.prove();
        formula.setProven(proven);

        if (projectId.isPresent()) {
            uploadProofFiles();
            deleteTemporarySourceDirectories();
        }
        deleteTemporaryProofFolder();

        reportResult(proven);
        keepResultAvailableForOneHour();
        onFinished.run();
    }

    private void uploadProofFiles() {
        Path proofFolder = context.build().getProofFolder();
        try {
            List<Path> proofFiles = findGeneratedProofFiles(proofFolder);
            Set<String> includeFileNames = collectIncludeFileNames();
            for (Path proofFile : proofFiles) {
                uploadProofFile(proofFile, proofFolder, includeFileNames);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private List<Path> findGeneratedProofFiles(Path proofFolder) throws IOException {
        return Files.find(proofFolder, 10, (path, attributes) -> {
            String pathString = path.toString();
            return pathString.endsWith(".key") || pathString.endsWith(".proof");
        }).toList();
    }

    private Set<String> collectIncludeFileNames() {
        Set<String> includeFileNames = new HashSet<>();
        List<Path> includeFiles = context.build().getIncludeFiles();
        if (includeFiles != null) {
            includeFiles.forEach(file -> includeFileNames.add(file.getFileName().toString()));
        }
        return includeFileNames;
    }

    private void uploadProofFile(Path proofFile, Path proofFolder, Set<String> includeFileNames) throws IOException {
        String fileName = proofFile.getFileName().toString();
        String folderName = determineTargetFolderName(proofFile, proofFolder, fileName, includeFileNames);
        Path uploadPath = Path.of("proofs/" + folderName + "/").resolve(fileName);
        filesController.uploadBytes(Files.readAllBytes(proofFile), projectId.get(), uploadPath);
    }

    private String determineTargetFolderName(Path proofFile, Path proofFolder, String fileName, Set<String> includeFileNames) {
        Path relativePath = proofFolder.relativize(proofFile);
        if (!includeFileNames.contains(fileName) && relativePath.getNameCount() > 1) {
            // Proof files are written to <proofFolder>/<Type>_<Name>/<tmp>/, see KeYProof.
            return relativePath.getName(0).toString();
        }
        // Include files (e.g. generatedPredicates.key) are copied next to every proof;
        // they get their own folder named after the file. Strip the extension first so
        // they don't end up in a folder named "<name>.key".
        int extensionStart = fileName.lastIndexOf('.');
        String baseName = extensionStart > 0 ? fileName.substring(0, extensionStart) : fileName;
        return baseName.split("_")[0];
    }

    private void deleteTemporaryProofFolder() {
        deleteDirectory(context.build().getProofFolder());
    }

    private void deleteTemporarySourceDirectories() {
        deleteParentOfFirst(context.build().getIncludeFiles());
        deleteParentOfFirst(context.build().getJavaSrcFiles());
        deleteParentOfFirst(context.build().getExistingProofFiles());
    }

    private void deleteParentOfFirst(List<Path> files) {
        files.stream().findFirst().ifPresent(file -> deleteDirectory(file.getParent()));
    }

    private void deleteDirectory(Path directory) {
        try {
            FileUtil.deleteDirectory(directory);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void reportResult(boolean proven) {
        hasResult = true;
        log("verification complete");
        if (proven) {
            log("all statements were proven successfully!");
        } else {
            log("WebCorC was unable to prove all of your statements. See the log for further information...");
        }
    }

    private void keepResultAvailableForOneHour() {
        //Keep job output and result available for some time before it is deleted
        try {
            Thread.sleep(Duration.ofHours(1));
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    /**
     * Proves the formula. A missing root statement (an empty program) counts as unproven, and an
     * unexpected exception is logged and counts as unproven too, so the job always completes and
     * reports a result instead of leaving the client waiting.
     *
     * @return whether the formula is proven
     */
    private boolean prove() {
        if (formula.getStatement() == null) {
            log("ERROR: The program has no statement yet, so there is nothing to prove!");
            return false;
        }
        try {
            return formula.getStatement().prove(context.build());
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Verification failed with an unexpected error", e);
            log("ERROR: Verification failed with an unexpected error: " + e);
            return false;
        }
    }

    public void addListener(Function<String, Boolean> listener) {
        listeners.add(listener);
    }

    private void log(String message) {
        String line = String.format(LOGGER_FORMAT, this.getCurrentTimestamp(), message);
        log += line;

        //Call all listeners with the same timestamped line that is replayed from the log on connect.
        //The listener returns true if it detects that its WebSocket connection was closed,
        //so it will be removed from the listener pool
        String liveLine = line.stripTrailing();
        listeners.removeIf(l -> l.apply(liveLine));
    }

    private String getCurrentTimestamp() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("'['HH:mm:ss']'");
        return LocalTime.now().format(formatter);
    }

    private void listDirectory(Path dir) {
        System.out.println("LISTING DIRECTORY: " + dir);
        if (!Files.exists(dir) || !Files.isDirectory(dir)) {
            System.out.println("Error: Path is not a valid directory: " + dir);
            return;
        }

        try (Stream<Path> stream = Files.list(dir)) {

            stream.forEach(path -> {
                String fileName = path.getFileName().toString();
                if (Files.isDirectory(path)) {
                    fileName += "/";
                }
                System.out.println(fileName);
            });

        } catch (IOException e) {
            System.err.println("Failed to read directory: " + e.getMessage());
        }
    }
}
