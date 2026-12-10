package edu.kit.cbc.common.corc.proof;

import de.uka.ilkd.key.proof.Proof;
import edu.kit.cbc.common.corc.KeYInteraction;
import edu.kit.cbc.common.corc.cbcmodel.Assignment;
import edu.kit.cbc.common.corc.cbcmodel.Condition;
import edu.kit.cbc.common.corc.cbcmodel.JavaVariable;
import edu.kit.cbc.common.corc.cbcmodel.JavaVariableKind;
import edu.kit.cbc.common.corc.parsing.condition.ast.ExistsTree;
import edu.kit.cbc.common.corc.parsing.condition.ast.ForAllTree;
import edu.kit.cbc.common.corc.parsing.condition.ast.OldTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.ArrayAcessTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.BinaryOperationTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.CallTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.IdentTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.Tree;
import edu.kit.cbc.common.corc.parsing.parser.ast.UnaryOperationTree;
import io.micronaut.serde.annotation.Serdeable;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.StringJoiner;
import java.util.stream.Collectors;
import lombok.Builder;

@Builder
@Serdeable
public class KeYProof {

    // Included files are copied next to the generated .key file (see createProofFile),
    // so they are referenced by file name only instead of a fragile "../../.." + absolute path.
    private static final String INCLUDE_FILES = "\\include  \"%s\";\n";
    private static final String INCLUDE_JAVA_DIRECTORIES = "\\javaSource  \"../../..%s\";\n";
    private static final String KEY_HEADER = """
        \\programVariables {
            %s
        Heap heapAtPre;}
        """;

    private static final String KEY_BODY = """
        \\problem{(
            %s
            & %s
            & wellFormed(heap)) -> {heapAtPre := heap %s}
        \\<{%s}\\>
        (%s)
        }
        """;

    private static final String PROGRAM_VARIABLE_SEPARATOR = "\n\t";
    private static final String INCLUDED_FILES_SEPARATOR = ", ";
    private static final String GLOBAL_CONDITIONS_SEPARATOR = " & ";

    private final List<Path> includedFiles;
    private final List<Path> javaSrcFiles;
    private final List<Path> javaSrcDirectories;
    private final List<Path> existingProofFiles;
    private final Path proofFolder;
    private final Condition preCondition;
    private final Condition postCondition;
    private final String statementName;
    // Folder (below the proof folder) the proof files of the statement are written to, e.g. "Rep_Loop".
    private final String folderName;
    private final String programStatement;
    private final List<JavaVariable> programVariables;
    private final List<Condition> globalConditions;
    private final List<Assignment> additionalAssignments;

    public boolean execute() {
        try {
            File keyFile = this.createProofFile();
            System.out.println("Created proof file: " + keyFile.getAbsolutePath());
            Proof proof = KeYInteraction.startKeyProof(keyFile, false);
            System.out.println("Proof result: " + (proof != null && proof.closed()));
            return proof != null && proof.closed();
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    private File createProofFile() throws IOException {
        Path statementFolder = Files.createDirectories(proofFolder.resolve(folderName));
        Path tmpDir = Files.createTempDirectory(statementFolder, statementName);
        this.includedFiles.forEach(file -> {
            try {
                Files.copy(file, tmpDir.resolve(file.getFileName()));
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });

        int currentProofNumber = 0;
        Path keyFilePath = tmpDir.resolve(String.format("%s_%d.key", statementName, currentProofNumber));

        while (isIllegalFilePath(keyFilePath)) {
            keyFilePath = tmpDir.resolve(String.format("%s_%d.key", statementName, currentProofNumber++));
        }

        Path keyFile = Files.createFile(keyFilePath);
        Files.write(keyFile, this.toString().getBytes());
        return keyFile.toFile();
    }

    private boolean isIllegalFilePath(Path keyFilePath) {
        return Files.exists(keyFilePath) || this.existingProofFiles.stream().map(Path::getFileName)
            .anyMatch(name -> name.equals(keyFilePath.getFileName()));
    }

    @Override
    public String toString() {
        return this.generateKeYHeader() + generateKeYBody();
    }

    private String generateKeYHeader() {
        StringJoiner header  = new StringJoiner("");

        this.extractOldVariables(
            this.postCondition.getParsedCondition(),
            this.additionalAssignments,
            this.programVariables
        );

        for (Path included : this.includedFiles) {
            header.add(INCLUDE_FILES.formatted(included.getFileName()));
        }

        for (Path javaSource : this.javaSrcDirectories) {
            header.add(INCLUDE_JAVA_DIRECTORIES.formatted(javaSource));
        }

        header.add(KEY_HEADER.formatted(this.printProgramVariables()));

        return header.toString();
    }

    private String generateKeYBody() {
        StringBuilder assignments = new StringBuilder();

        for (Assignment ass : this.additionalAssignments) {
            assignments.append(String.format("|| %s := %s", ass.variableName(), ass.assign()));
        }

        return String.format(
            KEY_BODY,
            this.preCondition.asJML(),
            this.printGlobalConditions().isEmpty() ? "true" : this.printGlobalConditions(),
            assignments,
            this.programStatement,
            this.postCondition.asJML()
        );
    }

    private String printProgramVariables() {
        return this.programVariables.stream().map(JavaVariable::toString)
            .collect(Collectors.joining(PROGRAM_VARIABLE_SEPARATOR));
    }

    private String printGlobalConditions() {
        return this.globalConditions.stream().map(Condition::asJML)
            .collect(Collectors.joining(GLOBAL_CONDITIONS_SEPARATOR));
    }

    private String printIncludedFiles() {
        return this.includedFiles.stream().map(Path::toString)
            .collect(Collectors.joining(INCLUDED_FILES_SEPARATOR));
    }

    private void extractOldVariables(Tree tree, List<Assignment> assignments, List<JavaVariable> variables) {
        if (tree instanceof OldTree(IdentTree variable)) {
            String varName = variable.name();
            String oldVarName = varName + "_oldVal";
            String javaVar = variables.stream()
                .map(JavaVariable::getName)
                .filter(name -> name.endsWith(" " + varName))
                .findFirst()
                .map(name -> name.substring(0, name.length() - varName.length()) + oldVarName)
                .orElse("int " + oldVarName);
            if (variables.stream().noneMatch(var -> var.getName().equals(javaVar))) {  
                assignments.add(new Assignment(oldVarName, varName));
                variables.add(new JavaVariable(javaVar, JavaVariableKind.LOCAL));
            }
        } else if (tree instanceof BinaryOperationTree binOp) {
            this.extractOldVariables(binOp.lhs(), assignments, variables);
            this.extractOldVariables(binOp.rhs(), assignments, variables);
        } else if (tree instanceof UnaryOperationTree unOp) {
            this.extractOldVariables(unOp.expr(), assignments, variables);
        } else if (tree instanceof ForAllTree forAll) {
            this.extractOldVariables(forAll.condition(), assignments, variables);
        } else if (tree instanceof ExistsTree exists) {
            this.extractOldVariables(exists.condition(), assignments, variables);
        } else if (tree instanceof CallTree call) {
            for (Tree param : call.params()) {
                this.extractOldVariables(param, assignments, variables);
            }
        } else if (tree instanceof ArrayAcessTree arrayAccess) {
            this.extractOldVariables(arrayAccess.expr(), assignments, variables);
        }
    }
}
