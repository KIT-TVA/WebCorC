package edu.kit.cbc.common.corc.cbcmodel.statements;

import edu.kit.cbc.common.corc.cbcmodel.Condition;
import edu.kit.cbc.common.corc.proof.ProofContext;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class CompositionStatement extends AbstractStatement {

    @Override
    public String typeAbbreviation() {
        return "Seq";
    }

    private AbstractStatement firstStatement;
    private AbstractStatement secondStatement;
    private Condition intermediateCondition;

    @Override
    public boolean prove(ProofContext proofContext) {
        boolean firstProve = this.proveChild(firstStatement, "first statement", proofContext);
        boolean secondProve = this.proveChild(secondStatement, "second statement", proofContext);

        if (!firstProve) {
            proofContext.getLogger().accept("ERROR: The statement " + this.getName() + " could not be proven due to it's first "
                + "statement!");
        }

        if (!secondProve) {
            proofContext.getLogger().accept("ERROR: The statement " + this.getName() + " could not be proven due to it's second "
                + "statement!");
        }

        this.isProven = firstProve && secondProve;

        return firstProve && secondProve;
    }

    @Override
    public boolean hasUnrefinedParts() {
        return isUnrefined(firstStatement) || isUnrefined(secondStatement);
    }

    @Override
    public String generateCode() {
        return childCode(firstStatement) + "\n" +  childCode(secondStatement);
    }

    @Override
    public String generateCodeForProof() {
        return childCodeForProof(firstStatement) + "\n" +  childCodeForProof(secondStatement);
    }
}
