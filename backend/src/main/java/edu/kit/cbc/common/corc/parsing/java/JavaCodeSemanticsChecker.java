package edu.kit.cbc.common.corc.parsing.java;

import static edu.kit.cbc.common.corc.parsing.java.JavaFileChecker.JAVA_LANGUAGE_LEVEL;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.Problem;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.resolution.UnsolvedSymbolException;
import com.github.javaparser.symbolsolver.JavaSymbolSolver;
import com.github.javaparser.symbolsolver.javaparsermodel.JavaParserFactory;
import com.github.javaparser.symbolsolver.resolution.typesolvers.CombinedTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.JavaParserTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.ReflectionTypeSolver;
import edu.kit.cbc.common.corc.cbcmodel.JavaVariable;
import edu.kit.cbc.common.corc.parsing.SemanticException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;
import java.util.stream.Collectors;

public class JavaCodeSemanticsChecker {
    private final List<JavaVariable> variables;
    private final List<Path> javaFiles;
    
    public JavaCodeSemanticsChecker(Scope scope) {
        this.variables = new ArrayList<>(scope.getJavaVariables());
        this.javaFiles = new ArrayList<>(scope.getJavaFiles());
    }

    public void check(String sourceCode) throws SemanticException {
        CombinedTypeSolver typeSolver = new CombinedTypeSolver(
            new ReflectionTypeSolver()
        );

        this.javaFiles.stream()
            .map(file -> file.toAbsolutePath().getParent())
            .distinct()
            .forEach(dir -> typeSolver.add(new JavaParserTypeSolver(dir)));

        ParserConfiguration cfg = new ParserConfiguration()
            .setSymbolResolver(new JavaSymbolSolver(typeSolver))
            .setLanguageLevel(JAVA_LANGUAGE_LEVEL);

        JavaParser parser = new JavaParser(cfg);

        StringJoiner joiner = new StringJoiner(", ");
        this.variables.forEach(
            it -> joiner.add(it.getType() + " " + it.getName())
        );

        ParseResult<CompilationUnit> result = parser.parse("""
            class AUTO_GENERATED {
            static void auto_generated(%s) {
            %s
            }
            }
            """.formatted(joiner, sourceCode));

        System.out.printf("""
        class AUTO_GENERATED {
        static void auto_generated(%s) {
        %s
        }
        }
        %n""", joiner, sourceCode);

        if (!result.isSuccessful()) {
            throw new SemanticException(
                result.getProblems().stream()
                    .map(Problem::getMessage)
                    .collect(Collectors.joining())
            );
        }

        CompilationUnit compilationUnit = result.getResult().orElseThrow();
        Set<String> undefined = new LinkedHashSet<>();

        for (NameExpr name : compilationUnit.findAll(NameExpr.class)) {
            try {
                name.resolve();
            } catch (UnsolvedSymbolException e) {
                // The name might be a type qualifier, such as Math in Math.max().
                if (!JavaParserFactory.getContext(name, typeSolver)
                    .solveType(name.getNameAsString(), null)
                    .isSolved()) {
                    undefined.add(
                        "variable '" + name.getNameAsString() + "'" + where(name)
                    );
                }
            }
        }

        for (MethodCallExpr call : compilationUnit.findAll(MethodCallExpr.class)) {
            try {
                call.resolve();
            } catch (UnsolvedSymbolException | UnsupportedOperationException e) {
                undefined.add(
                    "method '" + call.getNameAsString() + "()'" + where(call)
                );
            }
        }

        for (ObjectCreationExpr neo : compilationUnit.findAll(ObjectCreationExpr.class)) {
            try {
                neo.resolve();
            } catch (UnsolvedSymbolException | UnsupportedOperationException e) {
                undefined.add(
                    "type '" + neo.getTypeAsString() + "'" + where(neo)
                );
            }
        }

        if (!undefined.isEmpty()) {
            throw new SemanticException(
                "Undefined symbols: " + String.join("; ", undefined)
            );
        }
    }
    
    private static String where(Node n) {
        return n.getRange().map(r -> " (line " + (r.begin.line - 2) + ")").orElse("");
    }
}
