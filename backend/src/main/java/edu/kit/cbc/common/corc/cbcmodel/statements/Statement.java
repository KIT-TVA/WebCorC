package edu.kit.cbc.common.corc.cbcmodel.statements;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.github.javaparser.ParseProblemException;
import com.github.javaparser.Problem;
import com.github.javaparser.StaticJavaParser;
import edu.kit.cbc.common.corc.parsing.ParseException;
import edu.kit.cbc.common.corc.parsing.TokenSource;
import edu.kit.cbc.common.corc.parsing.lexer.Lexer;
import edu.kit.cbc.common.corc.parsing.parser.ast.Tree;
import edu.kit.cbc.common.corc.parsing.program.ProgramLexer;
import edu.kit.cbc.common.corc.parsing.program.ProgramParser;
import edu.kit.cbc.common.corc.parsing.program.ProgramPrinter;
import edu.kit.cbc.common.corc.proof.KeYProof;
import edu.kit.cbc.common.corc.proof.KeYProofGenerator;
import edu.kit.cbc.common.corc.proof.ProofContext;
import io.micronaut.serde.annotation.Serdeable;
import java.util.stream.Collectors;
import lombok.Data;

@Data
@Serdeable
public class Statement extends AbstractStatement {
    private static final String SOURCE_CODE_BLOCK_FORMAT = "{ %s }";
    

    @Override
    public String typeAbbreviation() {
        return "Asgn";
    }

    private String programStatement;
    @JsonIgnore
    private Tree programTree;

    public void setProgramStatement(String programStatement) {
        this.programStatement = programStatement;
        
        try {
            var blockStatement = StaticJavaParser.parseBlock(SOURCE_CODE_BLOCK_FORMAT.formatted(programStatement));
            for (var statement : blockStatement.getStatements()) {
                if (statement.isExpressionStmt()) {
                    var checkableStatement = statement.asExpressionStmt().getExpression();
                    if (!checkableStatement.isAssignExpr() && !checkableStatement.isVariableDeclarationExpr()) {
                        throw new ParseException("Expression: " + statement + " is not assignment or variable declaration");
                    }
                } else {
                    throw new ParseException(statement + " is not expression statement");
                }
            }
        } catch (ParseProblemException e) {
            throw new ParseException(e.getProblems().stream().map(Problem::getMessage).collect(Collectors.joining(System.lineSeparator())));
        }

        //TODO: remove old parser then new one can do everything
        /*Lexer lexer = ProgramLexer.forString(programStatement);
        TokenSource source = new TokenSource(lexer);
        ProgramParser parser = new ProgramParser(source);
        this.programTree = parser.parse();*/
    }

    @Override
    public boolean prove(ProofContext proofContext) {
        KeYProofGenerator proofGenerator = new KeYProofGenerator(proofContext);
        KeYProof proof = proofGenerator.generateStatement(this);

        this.isProven = proof.execute();

        return this.isProven();
    }

    @Override
    public String generateCode() {
        return ProgramPrinter.print(programTree);
    }

    @Override
    public String generateCodeForProof() {
        return this.generateCode();
    }
}
