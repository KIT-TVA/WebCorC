package edu.kit.cbc.common.corc.parsing.java;

import edu.kit.cbc.common.corc.cbcmodel.JavaVariable;
import edu.kit.cbc.common.corc.cbcmodel.Predicate;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Immutable collection of all symbols (variables, classes with their methods,
 * and JML predicates) that can be referenced at a certain point during parsing.
 * Every modification returns a new Scope; instances are safely shareable.
 */
public final class Scope {
    private final Set<JavaVariable> variables;
    private final Set<JavaClass> classes;
    private final Set<Predicate> predicates;

    private Scope(Set<JavaVariable> variables, Set<JavaClass> classes, Set<Predicate> predicates) {
        this.variables  = Set.copyOf(variables);
        this.classes    = Set.copyOf(classes);
        this.predicates = Set.copyOf(predicates);
    }

    public static Scope empty() {
        return new Scope(Set.of(), Set.of(), Set.of());
    }

    public Scope withVariable(JavaVariable variable) {
        Set<JavaVariable> variables = new HashSet<>(this.variables);
        variables.add(variable);
        return new Scope(
            variables,
            this.classes,
            this.predicates
        );
    }

    public Scope withVariables(List<JavaVariable> newVariables) {
        Set<JavaVariable> variables = new HashSet<>(this.variables);
        variables.addAll(newVariables);

        return new Scope(
            variables,
            this.classes,
            this.predicates
        );
    }

    public Scope withClasses(List<JavaClass> javaClasses) {
        Set<JavaClass> classes = new HashSet<>(this.classes);
        classes.addAll(javaClasses);

        return new Scope(
            this.variables,
            classes,
            this.predicates
        );
    }

    public Scope withPredicates(List<Predicate> newPredicates) {
        Set<Predicate> predicates = new HashSet<>(this.predicates);
        predicates.addAll(newPredicates);

        return new Scope(
            this.variables,
            this.classes,
            predicates
        );
    }

    public Scope mergedWith(Scope other) {
        return new Scope(
            union(this.variables, other.variables),
            union(this.classes, other.classes),
            union(this.predicates, other.predicates)
        );
    }

    public Scope withRetainedClasses(String... classNames) {
        List<String> classNameList = Arrays.asList(classNames);
        return new Scope(
            this.variables,
            this.classes.stream().filter(it ->
                classNameList.contains(it.name())
            ).collect(Collectors.toSet()),
            this.predicates
        );
    }
    
    public List<Path> getJavaFiles() {
        return this.classes.stream().map(JavaClass::position).toList();
    }
    
    public List<JavaVariable> getJavaVariables() {
        return new ArrayList<>(this.variables);
    }

    public boolean containsVariableWithName(String name) {
        return variables.stream().anyMatch(variable ->
            variable.getName().equals(name)
        );
    }

    public boolean containsClass(String className) {
        return classes.stream().anyMatch(currentClass ->
            currentClass.name().equals(className)
        );
    }

    public boolean containsMethod(String methodName, int argumentCount) {
        return classes.stream().flatMap(currentClass ->
                currentClass.methods().stream()
            ).anyMatch(method ->
            method.name().equals(methodName)
            && method.parameter().size() == argumentCount
        );
    }

    public boolean containsPredicate(String name, int argumentCount) {
        return predicates.stream().anyMatch(predicate ->
            name.equals(predicate.getName()) && predicate.getArgumentCount() == argumentCount
        );
    }

    public boolean containsMethodOrPredicate(String name, int argumentCount) {
        return containsMethod(name, argumentCount) || containsPredicate(name, argumentCount);
    }

    private static <T> Set<T> union(Set<T> a, Set<T> b) {
        Set<T> copy = new HashSet<>(a);
        copy.addAll(b);
        return copy;
    }
}