package edu.kit.cbc.common.corc.parsing.java;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseProblemException;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import edu.kit.cbc.common.corc.cbcmodel.JavaVariable;
import edu.kit.cbc.common.corc.cbcmodel.JavaVariableKind;
import edu.kit.cbc.common.corc.parsing.SemanticException;
import edu.kit.cbc.projects.files.controller.FilesController;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public final class JavaFileChecker {
    public static final ParserConfiguration.LanguageLevel JAVA_LANGUAGE_LEVEL = ParserConfiguration.LanguageLevel.JAVA_17;

    private final Optional<String> projectId;
    private final FilesController filesController;

    public JavaFileChecker(Optional<String> projectId, FilesController filesController) {
        this.projectId = projectId;
        this.filesController = filesController;
    }

    public Scope checkFiles() throws SemanticException {
        // Without a project there are no Java files to check. An empty project id must not be
        // passed on to the file storage: it would list the files of all projects in the bucket.
        if (projectId.isEmpty() || projectId.get().isBlank()) {
            return Scope.empty();
        }

        List<Path> paths;

        try {
            paths = filesController.retrieveFiles(projectId.get(), ".java", "");
        } catch (IOException e) {
            throw new SemanticException("could not load all java files of project");
        }

        Scope scope = Scope.empty();
        for (Path path : paths) {
            File file = path.toFile();
            Optional<List<JavaClass>> classesAndMethods = getClassAndMethod(file);
            if (classesAndMethods.isPresent()) {
                scope = scope.withClasses(classesAndMethods.get());
            } else {
                throw new SemanticException(file.getName() + " is not valid");
            }
        }

        return scope;
    }

    private static Optional<List<JavaClass>> getClassAndMethod(File file) {
        try {
            ParserConfiguration configuration = new ParserConfiguration();
            configuration.setLanguageLevel(JAVA_LANGUAGE_LEVEL);
            JavaParser javaParser = new JavaParser(configuration);
            ParseResult<CompilationUnit> parseResult =  javaParser.parse(file);

            if (!parseResult.isSuccessful()) {
                return Optional.empty();
            }

            Optional<CompilationUnit> compilationUnit = parseResult.getResult();

            return compilationUnit.map(unit -> unit.findAll(ClassOrInterfaceDeclaration.class)
                    .stream()
                    .filter(foundClass -> !foundClass.isInterface())
                    .map(foundClass ->
                        new JavaClass(
                            foundClass.getNameAsString(),

                            foundClass.getMethods().stream().map(method ->
                                new JavaMethod(
                                    method.getNameAsString(),
                                    method.getParameters().stream().map(parameter ->
                                        new JavaVariable(
                                            parameter.getTypeAsString(),
                                            parameter.getNameAsString(),
                                            JavaVariableKind.LOCAL
                                        )
                                    ).toList()
                                )
                            ).toList(),
                            file.toPath()
                        )

                    ).toList());
        } catch (ParseProblemException | FileNotFoundException e) {
            // The file contains syntax errors or could not be found
            return Optional.empty();
        }
    }
}
