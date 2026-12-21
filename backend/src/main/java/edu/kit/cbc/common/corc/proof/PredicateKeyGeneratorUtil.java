package edu.kit.cbc.common.corc.proof;

import edu.kit.cbc.common.corc.FileUtil;
import edu.kit.cbc.common.corc.cbcmodel.Predicate;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Converts project predicates into the content of a KeY file
 * (\predicates declarations plus one \rules taclet per predicate).
 *
 * <p>Mirrors the frontend implementation in
 * {@code frontend/src/app/services/predicates/predicates-to-key.ts} so that
 * backend and frontend generate identical file content.
 */
public final class PredicateKeyGeneratorUtil {

    /** Base name of the generated KeY file. */
    private static final String GENERATED_PREDICATES_FILE_NAME = "generatedPredicates";
    private static final String GENERATED_PREDICATES_FILE_EXTENSION = ".key";
    private static final String PREDICATES_SECTION_START = "\\predicates {";
    private static final String RULES_SECTION_START = "\\rules {";
    private static final String SECTION_END = "}";
    /**
     * Matches an array length access like {@code a.length} so it can be
     * rewritten into the KeY function call {@code length(a)}.
     */
    private static final Pattern ARRAY_LENGTH_ACCESS_PATTERN =
        Pattern.compile("(^|\\s|;|\\()(\\w+)\\.length(?=\\s|;|\\+|-|\\)|$)");

    private PredicateKeyGeneratorUtil() {

    }

    /**
     * Writes the KeY file generated from the given predicates into a uniquely
     * numbered {@code generatedPredicates_N.key} file and returns its path.
     */
    public static Path generateKeyPredicatesFile(List<Predicate> predicates, List<Path> existingProofFiles)
        throws IOException {
        Path predicatesDirectory = Files.createTempDirectory(GENERATED_PREDICATES_FILE_NAME);
        Path predicatesFile = FileUtil.createUniqueNumberedFile(
            predicatesDirectory,
            GENERATED_PREDICATES_FILE_NAME,
            GENERATED_PREDICATES_FILE_EXTENSION,
            existingProofFiles
        );
        Files.writeString(predicatesFile, predicatesToKeY(predicates));
        return predicatesFile;
    }

    /**
     * Converts project predicates into the content of a KeY file
     * (\predicates declarations plus one \rules taclet per predicate).
     */
    public static String predicatesToKeY(List<Predicate> predicates) {
        StringBuilder keyFileContent = new StringBuilder();
        appendPredicatesSection(keyFileContent, predicates);
        appendRulesSection(keyFileContent, predicates);
        return keyFileContent.toString();
    }

    /** Appends the {@code \predicates} block declaring every predicate signature. */
    private static void appendPredicatesSection(StringBuilder keyFileContent, List<Predicate> predicates) {
        keyFileContent.append(PREDICATES_SECTION_START).append(System.lineSeparator());
        for (Predicate predicate : predicates) {
            String signatureWithOnlyTypes = signatureWithOnlyTypes(predicate.getSignature());
            keyFileContent.append(predicate.getName())
                .append("(")
                .append(signatureWithOnlyTypes)
                .append(");")
                .append(System.lineSeparator());
        }
        keyFileContent.append(SECTION_END).append(System.lineSeparator());
    }

    /** Appends the {@code \rules} block containing one taclet per predicate. */
    private static void appendRulesSection(StringBuilder keyFileContent, List<Predicate> predicates) {
        keyFileContent.append(RULES_SECTION_START).append(System.lineSeparator());
        for (Predicate predicate : predicates) {
            appendTaclet(keyFileContent, predicate);
        }
        keyFileContent.append(SECTION_END).append(System.lineSeparator());
    }

    /**
     * Appends the taclet of a single predicate. The taclet replaces every
     * occurrence of the predicate with its definition.
     */
    private static void appendTaclet(StringBuilder keyFileContent, Predicate predicate) {
        List<String> signatureTokens = parseSignatureTokens(predicate.getSignature());
        List<String> boundVariables = parseBoundVariables(predicate.getDefinition());

        keyFileContent.append(predicate.getName()).append(" {").append(System.lineSeparator());
        appendSchemaVariables(keyFileContent, signatureTokens, boundVariables);
        appendFindClause(keyFileContent, predicate);
        appendVarcondClause(keyFileContent, signatureTokens, boundVariables);
        appendReplacewithClause(keyFileContent, predicate);
        keyFileContent.append("\\heuristics(simplify)").append(System.lineSeparator());
        keyFileContent.append("};").append(System.lineSeparator());
    }

    /** Appends the schema variable declarations of a taclet. */
    private static void appendSchemaVariables(
        StringBuilder keyFileContent, List<String> signatureTokens, List<String> boundVariables) {
        for (String signatureToken : signatureTokens) {
            keyFileContent.append("\\schemaVar \\term ").append(signatureToken).append(";").append(System.lineSeparator());
        }
        for (String boundVariable : boundVariables) {
            keyFileContent.append("\\schemaVar \\variable ").append(boundVariable).append(";").append(System.lineSeparator());
        }
    }

    /** Appends the {@code \find} clause describing where the taclet is applicable. */
    private static void appendFindClause(StringBuilder keyFileContent, Predicate predicate) {
        String signatureWithOnlyNames = signatureWithOnlyNames(predicate.getSignature());
        keyFileContent.append("\\find(")
            .append(predicate.getName())
            .append("(")
            .append(signatureWithOnlyNames)
            .append("))")
            .append(System.lineSeparator());
    }

    /**
     * Appends the {@code \varcond} clause requiring every bound variable to be
     * not free in any predicate argument. Skipped when there are no bound variables.
     */
    private static void appendVarcondClause(
        StringBuilder keyFileContent, List<String> signatureTokens, List<String> boundVariables) {
        List<String> notFreeInConditions = buildNotFreeInConditions(signatureTokens, boundVariables);
        if (notFreeInConditions.isEmpty()) {
            return;
        }
        keyFileContent.append("\\varcond (")
            .append(String.join(", ", notFreeInConditions))
            .append(")")
            .append(System.lineSeparator());
    }

    /** Appends the {@code \replacewith} clause containing the predicate definition in KeY syntax. */
    private static void appendReplacewithClause(StringBuilder keyFileContent, Predicate predicate) {
        String definitionInKeYSyntax = definitionToKeY(predicate.getDefinition());
        keyFileContent.append("\\replacewith (")
            .append(definitionInKeYSyntax)
            .append(")")
            .append(System.lineSeparator());
    }

    /**
     * Builds one {@code \notFreeIn(boundVariable, signatureName)} condition for
     * every combination of bound variable and predicate argument name.
     */
    private static List<String> buildNotFreeInConditions(List<String> signatureTokens, List<String> boundVariables) {
        List<String> signatureNames = extractNonEmptyNames(signatureTokens);
        List<String> boundVariableNames = extractNonEmptyNames(boundVariables);
        List<String> notFreeInConditions = new ArrayList<>();
        for (String boundVariableName : boundVariableNames) {
            for (String signatureName : signatureNames) {
                notFreeInConditions.add("\\notFreeIn(" + boundVariableName + ", " + signatureName + ")");
            }
        }
        return notFreeInConditions;
    }

    /** Extracts the names of all tokens, ignoring tokens without a name. */
    private static List<String> extractNonEmptyNames(List<String> tokens) {
        return extractNamesFromSignatureTokens(tokens).stream()
            .filter(name -> !name.isEmpty())
            .toList();
    }

    /**
     * Extracts the variable declaration following every \forall/\exists of a definition:
     * {@code (\forall @private @whatnot int k; (...)) -> ["@private @whatnot int k"]}.
     */
    private static List<String> parseBoundVariables(String definition) {
        List<String> boundVariables = new ArrayList<>();
        String[] quantifiedExpressions = definition.split("\\\\forall|\\\\exists");
        for (int expressionIndex = 1; expressionIndex < quantifiedExpressions.length; expressionIndex++) {
            String quantifiedExpression = quantifiedExpressions[expressionIndex];
            if (quantifiedExpression.isEmpty()) {
                continue;
            }
            String boundVariable = quantifiedExpression.split(";", 2)[0];
            boundVariables.add(boundVariable);
        }
        return boundVariables;
    }

    /**
     * Splits the parameter list of a signature into type and name tokens:
     * {@code maxe(int[] A, int begin, int end, int m) -> ["int[] A", "int begin", "int end", "int m"]}.
     */
    private static List<String> parseSignatureTokens(String signature) {
        int openingParenthesisIndex = signature.indexOf("(");
        int closingParenthesisIndex = signature.indexOf(")");
        if (openingParenthesisIndex < 0 || closingParenthesisIndex < openingParenthesisIndex) {
            // Mirrors JavaScript substring clamping: signatures without a
            // parameter list behave like an empty parameter list.
            return List.of("");
        }
        String parameterList = signature.substring(openingParenthesisIndex + 1, closingParenthesisIndex);
        return Arrays.stream(parameterList.split(", |,"))
            .map(String::trim)
            .toList();
    }

    /**
     * Extracts the last identifier of every token:
     * {@code ["int[] A", "int begin"] -> ["A", "begin"]}.
     */
    private static List<String> extractNamesFromSignatureTokens(List<String> signatureTokens) {
        return signatureTokens.stream()
            .map(PredicateKeyGeneratorUtil::extractLastWord)
            .toList();
    }

    /**
     * Extracts the type of every token:
     * {@code ["int[] A", "int begin"] -> ["int[]", "int"]}.
     */
    private static List<String> extractTypesFromSignatureTokens(List<String> signatureTokens) {
        return signatureTokens.stream()
            .map(PredicateKeyGeneratorUtil::extractFirstWord)
            .toList();
    }

    private static String extractLastWord(String expression) {
        String[] words = expression.split(" ");
        return words[words.length - 1].trim();
    }

    private static String extractFirstWord(String expression) {
        String[] words = expression.split(" ");
        return words[0].trim();
    }

    private static String signatureWithOnlyNames(String signature) {
        return String.join(", ", extractNamesFromSignatureTokens(parseSignatureTokens(signature)));
    }

    private static String signatureWithOnlyTypes(String signature) {
        return String.join(", ", extractTypesFromSignatureTokens(parseSignatureTokens(signature)));
    }

    /**
     * Converts Java-like condition syntax into KeY syntax:
     * {@code a.length} becomes {@code length(a)}, {@code ==>} becomes {@code ->},
     * {@code &&} becomes {@code &}, {@code ||} becomes {@code |} and
     * {@code ==} becomes {@code =}.
     */
    private static String definitionToKeY(String definition) {
        String definitionWithFunctionStyleLengthAccess =
            ARRAY_LENGTH_ACCESS_PATTERN.matcher(definition).replaceAll("$1length($2)");
        return definitionWithFunctionStyleLengthAccess
            .replace("==>", "->")
            .replace("&&", "&")
            .replace("||", "|")
            .replace("==", "=");
    }
}
