package edu.kit.cbc;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import edu.kit.cbc.common.corc.cbcmodel.statements.AbstractStatement;
import edu.kit.cbc.common.corc.cbcmodel.statements.CompositionStatement;
import io.micronaut.serde.ObjectMapper;
import org.junit.jupiter.api.Test;

public class StatementDeserializationTest {

    @Test
    public void deserializesCompositionWithDanglingChildren() throws Exception {
        String json = """
            {"type":"COMPOSITION","name":"seq","isProven":false,
             "preCondition":{"condition":"true"},"postCondition":{"condition":"true"},
             "intermediateCondition":{"condition":"true"}}
            """;

        AbstractStatement statement = ObjectMapper.getDefault().readValue(json, AbstractStatement.class);

        assertInstanceOf(CompositionStatement.class, statement);
        assertNull(((CompositionStatement) statement).getFirstStatement());
    }
}
