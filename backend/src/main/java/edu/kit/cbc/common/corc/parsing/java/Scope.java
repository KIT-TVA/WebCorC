package edu.kit.cbc.common.corc.parsing.java;

import edu.kit.cbc.common.corc.cbcmodel.JavaVariable;
import edu.kit.cbc.common.corc.cbcmodel.JavaVariableKind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * This class holds all variables and Class Methods that can get called on a certain parsing.
 */
public class Scope {
    private final Set<JavaVariable> variables;
    private List<JavaClass> classes;

    public Scope() {
        this.variables = new HashSet<>();
        this.classes = new ArrayList<>();
    }

    /**
     * Copy Constructor.
     * @param scope other Scope to copy
     */
    public Scope(Scope scope) {
        this.variables = new HashSet<>(scope.variables);
        this.classes = new ArrayList<>(scope.classes);
    }

    public void addVariable(JavaVariable variable) {
        this.variables.add(variable);
    }

    public void addVariable(String variable) {
        this.addVariable(new JavaVariable(variable, JavaVariableKind.GLOBAL));
    }

    public boolean containsVariable(String variable) {
        //TODO: The contains is a major bug potention for example "i" is contained in "index" needs to be cleaned up with the rewrite of JavaVariable
        return this.variables.stream().anyMatch(it ->
            it.getName().contains(variable)
        );
    }

    public void addClass(JavaClass javaClass) {
        this.classes.add(javaClass);
    }

    public boolean containsClass(String className) {
        return this.classes.stream().anyMatch(it ->
            it.name().equals(className)
        );
    }

    /**
     * All classes that are not equal to the specified classNames get removed.
     * @param classNames The names of classes that should stay
     */
    public void filterClasses(String... classNames) {
        List<String> classNamesList = Arrays.asList(classNames);
        this.classes = this.classes.stream().filter(it ->
            classNamesList.contains(it.name())
        ).toList();
    }

    public boolean containsMethod(String methodName) {
        return this.classes.stream().map(JavaClass::methods).anyMatch(it ->
            it.stream().anyMatch(currentMethod ->
                currentMethod.name().equals(methodName)
            )
        );
    }

    public void merge(Scope otherScope) {
        this.variables.addAll(otherScope.variables);
        otherScope.classes.forEach(this::addClass);
    }

    public void addAllVariables(Set<String> variables) {
        variables.forEach(this::addVariable);
    }
}
