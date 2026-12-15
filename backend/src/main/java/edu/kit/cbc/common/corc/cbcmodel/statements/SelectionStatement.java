package edu.kit.cbc.common.corc.cbcmodel.statements;

import edu.kit.cbc.common.corc.cbcmodel.Condition;
import edu.kit.cbc.common.corc.parsing.condition.ConditionPrinter;
import edu.kit.cbc.common.corc.proof.KeYProof;
import edu.kit.cbc.common.corc.proof.KeYProofGenerator;
import edu.kit.cbc.common.corc.proof.ProofContext;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SelectionStatement extends AbstractStatement {

    @Override
    public String typeAbbreviation() {
        return "Sel";
    }

    private List<Condition> guards;
    private List<AbstractStatement> commands;
    private boolean isPreProven;

    @Override
    public boolean prove(ProofContext proofContext) {
        /*First Step: Prove that all commands are correct. Unrefined commands count as unproven.*/
        List<String> failedCommands = new ArrayList<>();
        for (int i = 0; i < this.commands.size(); i++) {
            AbstractStatement command = this.commands.get(i);
            if (!this.proveChild(command, "command " + (i + 1), proofContext)) {
                failedCommands.add(command == null ? "command " + (i + 1) + " (unrefined)" : command.getName());
            }
        }

        if (!failedCommands.isEmpty()) {
            proofContext.getLogger().accept(
                "ERROR: The proof of selection statement \"" + this.getName() + "\" failed, because of the following "
                    + "commands not being proven: " + String.join(", ", failedCommands));
        }

        /*Second Step: Prove that the precondition implies one of the guards. This does not depend on the
         * commands, so it also runs when some of them are unproven or unrefined.*/
        if (!this.isPreProven) {
            this.isPreProven = this.provePreImpliesGuards(proofContext);
        }

        this.isProven = failedCommands.isEmpty() && this.isPreProven;

        return this.isProven;
    }

    private boolean provePreImpliesGuards(ProofContext proofContext) {
        List<Condition> renamedGuards = this.getGuards().stream()
            .map(guard -> guard.rename(proofContext.getCbCFormula().getRenamings()))
            .toList();

        Condition joinedGuards = Condition.fromListToConditionOr(renamedGuards);

        KeYProofGenerator generator = new KeYProofGenerator(proofContext);
        KeYProof proof = generator.generateImplicationProof(
            this.getPreCondition().rename(proofContext.getCbCFormula().getRenamings()),
            joinedGuards,
            this
        );

        boolean proven = proof.execute();

        if (!proven) {
            proofContext.getLogger().accept("ERROR: P => G | G | G could not be proven for statement \"" + this.getName() + "\"");
        }

        return proven;
    }

    @Override
    public boolean hasUnrefinedParts() {
        return this.commands.stream().anyMatch(AbstractStatement::isUnrefined);
    }

    @Override
    public String generateCode() {
        StringBuilder ifBuilder = new StringBuilder();

        for (int i = 0; i < this.getGuards().size(); i++) {
            if (i > 0) {
                ifBuilder.append("else if (");
            } else {
                ifBuilder.append("if (");
            }
            ifBuilder.append(ConditionPrinter.print(this.guards.get(i).getParsedCondition()));
            ifBuilder.append(") {\n");
            ifBuilder.append(childCode(this.commands.get(i)));
            ifBuilder.append("}\n");
        }

        return ifBuilder.toString();
    }

    @Override
    public String generateCodeForProof() {

        StringBuilder ifBuilder = new StringBuilder();

        for (int i = 0; i < this.getGuards().size(); i++) {
            if (i > 0) {
                ifBuilder.append("else if (");
            } else {
                ifBuilder.append("if (");
            }
            ifBuilder.append(ConditionPrinter.print(this.guards.get(i).getParsedCondition()));
            ifBuilder.append(") {\n");
            ifBuilder.append(childCodeForProof(this.commands.get(i)));
            ifBuilder.append("}\n");
        }

        return ifBuilder.toString();
    }
}
