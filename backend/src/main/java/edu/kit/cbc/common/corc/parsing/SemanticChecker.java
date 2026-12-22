package edu.kit.cbc.common.corc.parsing;


import edu.kit.cbc.common.corc.cbcmodel.CbCFormula;
import edu.kit.cbc.common.corc.cbcmodel.Condition;
import edu.kit.cbc.common.corc.cbcmodel.JavaVariable;
import edu.kit.cbc.common.corc.cbcmodel.JavaVariableKind;
import edu.kit.cbc.common.corc.cbcmodel.Predicate;
import edu.kit.cbc.common.corc.cbcmodel.statements.AbstractStatement;
import edu.kit.cbc.common.corc.cbcmodel.statements.CompositionStatement;
import edu.kit.cbc.common.corc.cbcmodel.statements.SelectionStatement;
import edu.kit.cbc.common.corc.cbcmodel.statements.SmallRepetitionStatement;
import edu.kit.cbc.common.corc.cbcmodel.statements.Statement;
import edu.kit.cbc.common.corc.parsing.condition.ast.ExistsTree;
import edu.kit.cbc.common.corc.parsing.condition.ast.ForAllTree;
import edu.kit.cbc.common.corc.parsing.condition.ast.OldTree;
import edu.kit.cbc.common.corc.parsing.java.JavaCodeSemanticsChecker;
import edu.kit.cbc.common.corc.parsing.java.JavaFileChecker;
import edu.kit.cbc.common.corc.parsing.java.Scope;
import edu.kit.cbc.common.corc.parsing.parser.ast.ArrayAcessTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.BinaryOperationTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.CallTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.ClassCallTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.DoubleLiteralTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.FloatLiteralTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.IdentTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.LengthTree;
import edu.kit.cbc.common.corc.parsing.parser.ast.Tree;
import edu.kit.cbc.common.corc.parsing.parser.ast.UnaryOperationTree;
import edu.kit.cbc.common.corc.parsing.program.ast.AssignTree;
import edu.kit.cbc.common.corc.parsing.program.ast.BlockTree;
import edu.kit.cbc.common.corc.parsing.program.ast.StatementTree;
import edu.kit.cbc.projects.files.controller.FilesController;
import java.util.List;
import java.util.Optional;

public class SemanticChecker {

    private static final java.util.List<String> IGNORED_VARIABLES = java.util.List.of("true", "false", "null");

    public static void check(Optional<String> projectId, CbCFormula formula, FilesController filesController) throws SemanticException {
        Scope scope = SemanticChecker.checkVariables(formula);

        JavaFileChecker fileChecker = new JavaFileChecker(projectId, filesController);
        scope = scope.mergedWith(fileChecker.checkFiles());
        
        List<Predicate> predicates = SemanticChecker.checkPredicates(formula);

        if (formula.getGlobalConditions() != null) {
            for (Condition condition : formula.getGlobalConditions()) {
                checkCondition(condition, scope, predicates);
            }
        }

        SemanticChecker.checkStatement(formula.getStatement(), scope, predicates);
    }
    
    private static List<Predicate> checkPredicates(CbCFormula formula) throws SemanticException {
        List<Predicate> predicates = formula.getPredicates();

        for (Predicate predicate : predicates) {
            if (predicate.getArgumentCount() <= 0) {
                throw new SemanticException("The Predicate " + predicate.getName() + " has not enough Arguments");
            }
        }
        
        return predicates;
    }

    private static Scope checkVariables(CbCFormula formula) {
        Scope scope = Scope.empty();
        if (formula == null) {
            return scope;
        }

        if (formula.getJavaVariables() != null) {
            scope = scope.withVariables(formula.getJavaVariables());
        }

        return scope;
    }
    
    private static void checkSourceCode(String javaSource, Scope scope) throws SemanticException {
        JavaCodeSemanticsChecker checker = new JavaCodeSemanticsChecker(scope);
        checker.check(javaSource);
    }

    private static void checkStatement(AbstractStatement statement, Scope scope, List<Predicate> predicates)
            throws SemanticException {
        if (statement == null) {
            return;
        }

        checkCondition(statement.getPreCondition(), scope, predicates);
        checkCondition(statement.getPostCondition(), scope, predicates);

        switch (statement) {
            case CompositionStatement comp -> {
                checkCondition(comp.getIntermediateCondition(), scope, predicates);
                checkStatement(comp.getFirstStatement(), scope, predicates);
                checkStatement(comp.getSecondStatement(), scope, predicates);
            }
            case SelectionStatement sel -> {
                if (sel.getGuards() != null) {
                    for (Condition guard : sel.getGuards()) {
                        checkCondition(guard, scope, predicates);
                    }
                }
                if (sel.getCommands() != null) {
                    for (AbstractStatement cmd : sel.getCommands()) {
                        checkStatement(cmd, scope, predicates);
                    }
                }
            }
            case SmallRepetitionStatement rep -> {
                checkCondition(rep.getInvariant(), scope, predicates);
                checkCondition(rep.getVariant(), scope, predicates);
                checkCondition(rep.getGuard(), scope, predicates);
                checkStatement(rep.getLoopStatement(), scope, predicates);
            }
            case Statement stmt -> checkSourceCode(stmt.getProgramStatement(), scope);
            default -> {
            }
        }
    }

    private static void checkCondition(Condition condition, Scope scope, List<Predicate> predicates) throws SemanticException {
        if (condition == null) {
            return;
        }
        scope = scope.withPredicates(predicates);
        checkTree(condition.getParsedCondition(), scope);
    }

    private static void checkTree(Tree node, Scope scope) throws SemanticException {
        switch (node) {
            case ForAllTree forAll -> {
                Scope newScope = scope;
                if (forAll.variable() != null) {
                    newScope = scope.withVariable(
                        new JavaVariable("", forAll.variable().name(), JavaVariableKind.LOCAL));
                }
                checkTree(forAll.condition(), newScope);
            }
            case ExistsTree exists -> {
                Scope newScope = scope;
                if (exists.variable() != null) {
                    newScope = scope.withVariable(new JavaVariable("", exists.variable().name(), JavaVariableKind.LOCAL));
                }
                checkTree(exists.condition(), newScope);
            }
            case IdentTree id -> {
                String name = id.name();
                if (!scope.containsVariableWithName(name) && IGNORED_VARIABLES.stream().noneMatch(name::equalsIgnoreCase)) {
                    throw new SemanticException("Variable '" + name + "' is used but not defined.");
                }
            }
            case LengthTree len -> {
                if (!scope.containsVariableWithName(len.variable())) {
                    throw new SemanticException("Variable '" + len.variable() + "' is used but not defined.");
                }
            }
            case ArrayAcessTree arr -> {
                checkTree(arr.name(), scope);
                checkTree(arr.expr(), scope);
            }
            case BinaryOperationTree bin -> {
                checkTree(bin.lhs(), scope);
                checkTree(bin.rhs(), scope);
            }
            case CallTree call -> {
                if (call.params() != null) {
                    if (scope.containsMethodOrPredicate(call.name().name(), call.params().size())) {
                        for (Tree param : call.params()) {
                            checkTree(param, scope);
                        }
                    } else {
                        throw new SemanticException("Method with the name '%s' and '%d' arguments could not get found%n".formatted(
                            call.name().name(),
                            call.params().size())
                        );
                    }
                }
            }
            case ClassCallTree classCall -> {
                if (classCall.name() != null) {
                    if (scope.containsClass(classCall.name().name())) {
                        Scope newScope = scope.withRetainedClasses(classCall.name().name());
                        checkTree(classCall.call(), newScope);
                    } else {
                        throw new SemanticException("Class '" + classCall.name().name() + "' is used but not defined.");
                    }
                }
            }
            case UnaryOperationTree un -> checkTree(un.expr(), scope);
            case AssignTree assign -> {
                checkTree(assign.name(), scope);
                checkTree(assign.expr(), scope);
            }
            case BlockTree block -> {
                if (block.statements() != null) {
                    for (StatementTree stmt : block.statements()) {
                        checkTree(stmt, scope);
                    }
                }
            }
            case OldTree old -> checkTree(old.variable(), scope);
            case FloatLiteralTree ignored -> throw new SemanticException("Float literals are not supported");
            case DoubleLiteralTree ignored -> throw new SemanticException("Double literals are not supported");
            default -> {
            }
        }

    }
}
