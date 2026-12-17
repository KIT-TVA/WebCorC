package edu.kit.cbc.common.corc.cbcmodel.statements;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import edu.kit.cbc.common.corc.cbcmodel.CbCFormula;
import edu.kit.cbc.common.corc.cbcmodel.Condition;
import edu.kit.cbc.common.corc.cbcmodel.StatementType;
import edu.kit.cbc.common.corc.codegeneration.Generatable;
import edu.kit.cbc.common.corc.proof.ProofContext;
import io.micronaut.serde.annotation.Serdeable;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Serdeable
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
@JsonSubTypes({
    @JsonSubTypes.Type(value = Statement.class, name = "STATEMENT"),
    @JsonSubTypes.Type(value = CompositionStatement.class, name = "COMPOSITION"),
    @JsonSubTypes.Type(value = ReturnStatement.class, name = "RETURN"),
    @JsonSubTypes.Type(value = SelectionStatement.class, name = "SELECTION"),
    @JsonSubTypes.Type(value = SkipStatement.class, name = "SKIP"),
    @JsonSubTypes.Type(value = SmallRepetitionStatement.class, name = "REPETITION")
})
public abstract class AbstractStatement implements Generatable {

    private String name;
    private StatementType type;
    private Condition preCondition;
    private Condition postCondition;

    /*
     * WARNING: Jackson will interpret this value as "proven" because the
     * preprocessor automatically removes the "is"
     * from the getters name -> "isProven" will be proven. The input JSON must
     * contain proven= instead of isProven.
     * Therefore this annotation is important, as it disables this feature. (I spent
     * hours finding this bug ~ Markus)
     */
    @JsonProperty(value = "isProven", required = true)
    protected boolean isProven;

    public abstract boolean prove(ProofContext proofContext);

    /**
     * Short name of the statement type, the same abbreviation the editor uses for default
     * statement names (e.g. "Rep" for a repetition).
     * Deliberately not named like a getter so it is not serialized.
     *
     * @return the type abbreviation
     */
    public abstract String typeAbbreviation();

    /**
     * Name of the folder the proofs of this statement are stored in: {@code <Type>_<Name>}.
     *
     * @return the proof folder name
     */
    public String proofFolderName() {
        return this.typeAbbreviation() + "_" + this.getName();
    }

    /**
     * Code emitted in place of a child statement that has not been refined yet (a dangling node).
     */
    public static final String UNREFINED_CODE = "// TODO: unrefined\n";

    /**
     * Whether this statement or any statement below it is a dangling node, i.e. a child that has
     * not been refined yet. Deliberately not named like a getter so it is not serialized.
     *
     * @return true if some part of this statement is still unrefined
     */
    public boolean hasUnrefinedParts() {
        return false;
    }

    /**
     * Whether the given child is missing or has unrefined parts itself.
     *
     * @param child the child statement, may be null
     * @return true if the child is not fully refined
     */
    protected static boolean isUnrefined(AbstractStatement child) {
        return child == null || child.hasUnrefinedParts();
    }

    /**
     * Proves a child statement. A missing child (a dangling node) is not proven at all: it is
     * reported and counts as unproven, because an unrefined statement is an open proof goal.
     *
     * @param child the child statement, may be null
     * @param role describes the child for the log, e.g. "first statement"
     * @param proofContext the proof context
     * @return whether the child is proven
     */
    protected boolean proveChild(AbstractStatement child, String role, ProofContext proofContext) {
        if (child == null) {
            proofContext.getLogger().accept("ERROR: The " + role + " of statement \"" + this.getName()
                + "\" is not refined yet and cannot be proven!");
            return false;
        }
        return child.prove(proofContext);
    }

    /**
     * Generates the code of a child statement, or a TODO comment if it is not refined yet.
     *
     * @param child the child statement, may be null
     * @return the generated code
     */
    protected static String childCode(AbstractStatement child) {
        return child == null ? UNREFINED_CODE : child.generateCode();
    }

    /**
     * Generates the proof code of a child statement, or a TODO comment if it is not refined yet.
     *
     * @param child the child statement, may be null
     * @return the generated code
     */
    protected static String childCodeForProof(AbstractStatement child) {
        return child == null ? UNREFINED_CODE : child.generateCodeForProof();
    }

}
