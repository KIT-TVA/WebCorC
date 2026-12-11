package edu.kit.cbc.common.corc.cbcmodel.statements;

import edu.kit.cbc.common.corc.cbcmodel.Condition;
import edu.kit.cbc.common.corc.parsing.condition.ConditionPrinter;
import edu.kit.cbc.common.corc.proof.KeYProof;
import edu.kit.cbc.common.corc.proof.KeYProofGenerator;
import edu.kit.cbc.common.corc.proof.ProofContext;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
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
        /*First Step: Prove that all commands are correct*/
        this.commands.forEach(
            System.out::println
        );

        this.guards.forEach(
            System.out::println
        );

        Map<AbstractStatement, Boolean> commandProofs = new HashMap<>();

        for (int i = 0; i < this.commands.size(); i++) {
            Condition condition = this.guards.get(i);
            AbstractStatement statement = this.commands.get(i);

            if (statement == null) {
                statement = new SkipStatement();
                statement.setPreCondition(Condition.fromListToConditionAnd(
                    List.of(this.getPreCondition(), condition)
                ));
                statement.setPostCondition(this.getPostCondition());
            }

            commandProofs.put(statement, statement.prove(proofContext));
        }

        if (commandProofs.containsValue(Boolean.FALSE)) {
            //Find statement that produces the problem
            Set<AbstractStatement> failedProofs = commandProofs.entrySet().stream()
                .filter(entry -> !entry.getValue())
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());

            proofContext.getLogger().accept(
                "ERROR: The proof of selection statement \"" + this.getName() + "\" failed, because of the following "
                    + "commands not being proven: ");
            failedProofs.forEach(stmt -> System.out.format("-%s%n", stmt.getName()));

            this.setProven(false);
            return false;
        }

        /*Second Step: Prove that the precondition implies one of the guards*/
        if (this.isPreProven()) {
            return true;
        }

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

        this.isPreProven = proof.execute();

        if (!this.isPreProven) {
            proofContext.getLogger().accept("ERROR: P => G | G | G could not be proven for statement \"" + this.getName() + "\"");
        }

        this.isProven = this.isPreProven;

        return this.isProven;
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
            ifBuilder.append(this.commands.get(i).generateCode());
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
            ifBuilder.append(this.commands.get(i).generateCodeForProof());
            ifBuilder.append("}\n");
        }

        return ifBuilder.toString();
    }
}
