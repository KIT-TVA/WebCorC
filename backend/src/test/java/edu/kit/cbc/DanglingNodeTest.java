package edu.kit.cbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.kit.cbc.common.corc.cbcmodel.Condition;
import edu.kit.cbc.common.corc.cbcmodel.statements.AbstractStatement;
import edu.kit.cbc.common.corc.cbcmodel.statements.CompositionStatement;
import edu.kit.cbc.common.corc.cbcmodel.statements.SelectionStatement;
import edu.kit.cbc.common.corc.cbcmodel.statements.SmallRepetitionStatement;
import edu.kit.cbc.common.corc.cbcmodel.statements.Statement;
import edu.kit.cbc.common.corc.proof.ProofContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Dangling nodes (children that are not refined yet) must not be proven: they count as unproven
 * and generate a TODO comment instead of code. None of these tests start a KeY proof.
 */
public class DanglingNodeTest {

    private final List<String> log = new ArrayList<>();
    private final ProofContext context = ProofContext.builder().logger(log::add).build();

    private static Statement assignment(String name, String program) {
        Statement statement = new Statement();
        statement.setName(name);
        statement.setProgramStatement(program);
        return statement;
    }

    @Test
    public void compositionWithoutChildrenIsUnprovenAndKeepsModel() {
        CompositionStatement composition = new CompositionStatement();
        composition.setName("seq");

        assertFalse(composition.prove(context));
        assertFalse(composition.isProven());
        assertNull(composition.getFirstStatement());
        assertNull(composition.getSecondStatement());
        assertTrue(log.stream().anyMatch(line -> line.contains("first statement") && line.contains("not refined")));
        assertTrue(log.stream().anyMatch(line -> line.contains("second statement") && line.contains("not refined")));
    }

    @Test
    public void compositionGeneratesTodoForMissingChild() {
        CompositionStatement composition = new CompositionStatement();
        composition.setFirstStatement(assignment("a", "x = 1;"));

        assertTrue(composition.hasUnrefinedParts());
        String code = composition.generateCode();
        assertTrue(code.contains("x = 1;"));
        assertTrue(code.contains(AbstractStatement.UNREFINED_CODE.trim()));
    }

    @Test
    public void selectionWithMissingCommandIsUnprovenAndKeepsModel() {
        SelectionStatement selection = new SelectionStatement();
        selection.setName("sel");
        selection.setGuards(List.of(Condition.fromString("x > 0")));
        selection.setCommands(Arrays.asList((AbstractStatement) null));
        selection.setPreProven(true);

        assertFalse(selection.prove(context));
        assertFalse(selection.isProven());
        assertNull(selection.getCommands().get(0));
        assertTrue(log.stream().anyMatch(line -> line.contains("command 1") && line.contains("not refined")));

        assertTrue(selection.hasUnrefinedParts());
        assertTrue(selection.generateCode().contains(AbstractStatement.UNREFINED_CODE.trim()));
    }

    @Test
    public void repetitionWithMissingLoopStatementSkipsOnlyVariantProof() {
        SmallRepetitionStatement repetition = new SmallRepetitionStatement();
        repetition.setName("rep");
        repetition.setGuard(Condition.fromString("x > 0"));
        repetition.setPreProven(true);
        repetition.setPostProven(true);

        assertFalse(repetition.prove(context));
        assertFalse(repetition.isProven());
        assertFalse(repetition.isVariantProven());
        assertNull(repetition.getLoopStatement());
        assertTrue(log.stream().anyMatch(line -> line.contains("loop statement") && line.contains("not refined")));
        assertTrue(log.stream().anyMatch(line -> line.contains("variant") && line.contains("fully refined")));

        assertTrue(repetition.hasUnrefinedParts());
        assertTrue(repetition.generateCode().contains(AbstractStatement.UNREFINED_CODE.trim()));
    }

    @Test
    public void nestedDanglingNodeMakesAncestorsUnrefined() {
        CompositionStatement inner = new CompositionStatement();
        inner.setFirstStatement(assignment("a", "x = 1;"));
        SmallRepetitionStatement repetition = new SmallRepetitionStatement();
        repetition.setLoopStatement(inner);

        assertTrue(repetition.hasUnrefinedParts());

        inner.setSecondStatement(assignment("b", "x = 2;"));
        assertFalse(repetition.hasUnrefinedParts());
        assertEquals(2, inner.generateCode().lines().filter(line -> line.contains("x =")).count());
    }
}
