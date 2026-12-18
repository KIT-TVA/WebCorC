package edu.kit.cbc.common.corc.proof;

import edu.kit.cbc.common.corc.FileUtil;
import edu.kit.cbc.common.corc.cbcmodel.Predicate;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class PredicateKeyGenerator {
    private final List<Predicate> predicates;

    public PredicateKeyGenerator(List<Predicate> predicates) {
        this.predicates = predicates;
    }
    
    public Path generateKeyPredicatesFile(List<Path> existingProofFiles) throws IOException {
        Path predicatesPath = Files.createTempDirectory("generatedPredicates");
        Path predicatesFile = FileUtil.createUniqueNumberedFile(
            predicatesPath, 
            "generatedPredicates", 
            ".key", 
            existingProofFiles
        );
        
        Files.write(predicatesFile, ("\\predicates {\n" +
                    "appears(int[], int, int, int);\n" +
                    "}\n" +
                    "\\rules {\n" +
                    "appears {\n" +
                    "\\schemaVar \\term int[] A;\n" +
                    "\\schemaVar \\term int x;\n" +
                    "\\schemaVar \\term int start;\n" +
                    "\\schemaVar \\term int end;\n" +
                    "\\schemaVar \\variable  int q;\n" +
                    "\\find(appears(A, x, start, end))\n" +
                    "\\varcond (\\notFreeIn(q, A), \\notFreeIn(q, x), \\notFreeIn(q, start), \\notFreeIn(q, end))\n" +
                    "\\replacewith (\\exists int q; (q >= start & q < end & A[q] = x))\n" +
                    "\\heuristics(simplify)\n" +
                    "};\n" +
                    "}\n").getBytes());
        //TODO: write actual Predicates key file
        
        return predicatesFile;
    }
}
