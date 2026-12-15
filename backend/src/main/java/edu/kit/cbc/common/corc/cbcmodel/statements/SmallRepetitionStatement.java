package edu.kit.cbc.common.corc.cbcmodel.statements;

import edu.kit.cbc.common.corc.cbcmodel.Condition;
import edu.kit.cbc.common.corc.parsing.condition.ConditionPrinter;
import edu.kit.cbc.common.corc.proof.KeYProof;
import edu.kit.cbc.common.corc.proof.KeYProofGenerator;
import edu.kit.cbc.common.corc.proof.ProofContext;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SmallRepetitionStatement extends AbstractStatement {

    @Override
    public String typeAbbreviation() {
        return "Rep";
    }

    private AbstractStatement loopStatement;
    private Condition variant;
    private Condition invariant;
    private Condition guard;
    private boolean isVariantProven;
    private boolean isPreProven;
    private boolean isPostProven;

    @Override
    public boolean prove(ProofContext proofContext) {
        KeYProofGenerator proofGenerator = new KeYProofGenerator(proofContext);
        /*First Step: Prove that loop statement is correct. An unrefined loop statement counts as unproven.*/
        boolean loopStatementProven = this.proveChild(loopStatement, "loop statement", proofContext);
        if (!loopStatementProven && loopStatement != null) {
            proofContext.getLogger().accept("ERROR: Proving the loop statement of statement \"" + this.getName() + "\" failed!");
        }

        /*The variant proof runs the code of the loop statement, so it is only meaningful once the loop
         * statement is fully refined. The remaining proofs do not depend on it and run in any case.*/
        if (!isVariantProven) {
            if (isUnrefined(loopStatement)) {
                proofContext.getLogger().accept("ERROR: The variant of statement \"" + this.getName()
                    + "\" cannot be proven until its loop statement is fully refined!");
            } else {
                KeYProof variantProof = proofGenerator.generateVariantProof(variant, invariant, guard, this);
                this.isVariantProven = variantProof.execute();

                if (!this.isVariantProven) {
                    proofContext.getLogger().accept("ERROR: Proving that the variant of statement \"" + this.getName() + "\" is a variant failed!");
                }
            }
        }

        if (!this.isPreProven) {
            KeYProof preImpliesInvariant = proofGenerator.generateImplicationProof(
                    this.getPreCondition(),
                    this.invariant,
                    this
            );
            this.isPreProven = preImpliesInvariant.execute();

            if (!this.isPreProven) {
                proofContext.getLogger().accept("ERROR: The implication of Pre => Invariant failed for statement: "
                    + this.getName());
            }
        }

        if (!this.isPostProven) {
            KeYProof postImpliesGuard = proofGenerator.generateImplicationProof(
                Condition.fromListToConditionAnd(List.of(this.invariant, Condition.not(this.guard))),
                this.getPostCondition(),
                this);
            this.isPostProven = postImpliesGuard.execute();

            if (!this.isPostProven) {
                proofContext.getLogger().accept("ERROR: The implication of (Invariant && !Guard) => Post failed for statement: "
                    + this.getName());
            }
        }

        this.isProven = loopStatementProven && this.isVariantProven && this.isPreProven && this.isPostProven;
        return this.isProven;
    }

    @Override
    public boolean hasUnrefinedParts() {
        return isUnrefined(loopStatement);
    }

    @Override
    public String generateCode() {
        final String whilePattern = """
            while (%s) {
                %s
            }
            
            """;

        return String.format(whilePattern, ConditionPrinter.print(guard.getParsedCondition()), childCode(loopStatement));
    }

    @Override
    public String generateCodeForProof() {
        //Do not generate Code for proof because no inner loops should be generated
        return "";
    }
}
