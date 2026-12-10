import {
  LocalDiagramFile,
  LocalDirectory,
} from "../services/project/types/api-elements";
import { Condition } from "../types/condition/condition";
import { LocalCBCFormula } from "../types/CBCFormula";
import { Position } from "../types/position";
import { Statement } from "../types/statements/simple-statement";
import { RepetitionStatement } from "../types/statements/repetition-statement";
import { RootStatement } from "../types/statements/root-statement";
import { CompositionStatement } from "../types/statements/composition-statement";
import { SelectionStatement } from "../types/statements/selection-statement";
import { JavaVariable } from "../types/JavaVariable";
import { SkipStatement } from "../types/statements/strong-weak-statement";
import { ProjectPredicate } from "../types/ProjectPredicate";

export interface ExampleProgram {
  name: string;
  icon: string;
  project: LocalDirectory;
  /** Predicates loaded into the predicate manager together with the example */
  predicates?: ProjectPredicate[];
}

/**
 * Example programs offered in the "Load example" dialog.
 * Every example here is also verified by the CI pipeline (frontend/e2e/verify-examples.ts),
 * so each one must be fully provable.
 */
export const EXAMPLE_PROGRAMS: ExampleProgram[] = [
  {
    name: "SimpleAddition",
    icon: "exposure_plus_1",
    project: new LocalDirectory("", [
      new LocalDiagramFile(
        "simpleAddition.diagram",
        new LocalCBCFormula(
          "SimpleAddition",
          new RootStatement(
            RootStatement.NAME,
            new Condition("i > 7"),
            new Condition("i > 8"),
            new Statement(
              "Increment",
              new Condition("i > 7"),
              new Condition("i > 8"),
              "i = i + 1;",
              new Position(0, 400),
            ),
            new Position(0, 0),
          ),
          [new JavaVariable("int i", "LOCAL")],
        ),
      ),
    ]),
  },
  {
    name: "LinearSearch",
    icon: "manage_search",
    project: new LocalDirectory("", [
      new LocalDiagramFile(
        "linearSearch.diagram",
        new LocalCBCFormula(
          "LinearSearch",
          new RootStatement(
            RootStatement.NAME,
            new Condition("appears(A, x, 0, A.length)"),
            new Condition("A[i] == x"),
            new CompositionStatement(
              "Seq1",
              new Condition("appears(A, x, 0, A.length)"),
              new Condition("A[i] == x"),
              new Condition("appears(A, x, 0, A.length) && i == A.length-1"),
              new Statement(
                "Init",
                new Condition("appears(A, x, 0, A.length)"),
                new Condition(
                  "appears(A, x, 0, A.length) && i == A.length-1",
                ),
                "i = A.length-1;",
                new Position(0, 800),
              ),
              new RepetitionStatement(
                "Loop",
                new Condition("appears(A, x, 0, A.length) && i == A.length-1"),
                new Condition("A[i] == x"),
                new Statement(
                  "LoopBody",
                  new Condition("!appears(A,x,i+1,A.length) && (A[i] != x)"),
                  new Condition("!appears(A,x,i+1,A.length)"),
                  "i = i-1;",
                  new Position(0, 1600),
                ),
                new Condition("i"),
                new Condition("!appears(A,x,i+1,A.length)"),
                new Condition("(A[i] != x)"),
                false,
                false,
                false,
                new Position(0, 1200),
              ),
              new Position(0, 400),
            ),
            new Position(0, 0),
          ),
          [
            new JavaVariable("int i", "LOCAL"),
            new JavaVariable("int x", "LOCAL"),
            new JavaVariable("int[] A", "LOCAL"),
          ],
          [
            new Condition("A != null"),
            new Condition("i >= 0 && i < A.length"),
            new Condition("A.length > 0"),
            new Condition("A.length < 10"),
            new Condition("appears(A,x,0,A.length)"),
          ],
        ),
        "file",
      ),
    ]),
    predicates: [
      {
        id: "0",
        name: "appears",
        signature: "appears(int[] A, int x, int start, int end)",
        definition: "\\exists int q; (q >= start && q < end && A[q] == x)",
      },
    ],
  },
  {
    name: "MaxElement",
    icon: "trending_up",
    project: new LocalDirectory("", [
      new LocalDiagramFile(
        "maxElement.diagram",
        new LocalCBCFormula(
          "MaxElement",
          new RootStatement(
            RootStatement.NAME,
            new Condition("A.length > 0"),
            new Condition("maxe(A, 0, A.length, i)"),
            new CompositionStatement(
              "Seq1",
              new Condition("A.length > 0"),
              new Condition("maxe(A, 0, A.length, i)"),
              new Condition("A.length > 0 && i == 0 && j == 1"),
              new CompositionStatement(
                "Seq2",
                new Condition("A.length > 0"),
                new Condition("A.length > 0 && i == 0 && j == 1"),
                new Condition("A.length > 0 && i == 0"),
                new Statement(
                  "InitI",
                  new Condition("A.length > 0"),
                  new Condition("A.length > 0 && i == 0"),
                  "i = 0;",
                  new Position(0, 1200),
                ),
                new Statement(
                  "InitJ",
                  new Condition("A.length > 0 && i == 0"),
                  new Condition("A.length > 0 && i == 0 && j == 1"),
                  "j = 1;",
                  new Position(825, 1200),
                ),
                new Position(0, 800),
              ),
              new RepetitionStatement(
                "Loop",
                new Condition("A.length > 0 && i == 0 && j == 1"),
                new Condition("maxe(A,0, A.length,i)"),
                new CompositionStatement(
                  "SeqLoop",
                  new Condition("maxe(A,0,j,i) && (j!=A.length)"),
                  new Condition("maxe(A,0,j,i)"),
                  new Condition("maxe(A,0,j+1,i)"),
                  new SelectionStatement(
                    "Sel1",
                    new Condition("maxe(A,0,j,i) && (j!=A.length)"),
                    new Condition("maxe(A,0,j+1,i)"),
                    [
                      new Condition("A[j] > A[i]"),
                      new Condition("A[j] <= A[i]"),
                    ],
                    [
                      new Statement(
                        "newMax",
                        new Condition(
                          "maxe(A,0,j,i) && (j!=A.length) && A[j] > A[i]",
                        ),
                        new Condition("maxe(A,0,j+1,i)"),
                        "i = j;",
                        new Position(600, 2000),
                      ),
                      new SkipStatement(
                        "Skip1",
                        new Condition(
                          "maxe(A,0,j,i) && (j!=A.length) && A[j] <= A[i]",
                        ),
                        new Condition("maxe(A,0,j+1,i)"),
                        new Position(0, 2000),
                      ),
                    ],
                    false,
                    new Position(0, 1575),
                  ),
                  new Statement(
                    "IncrementJ",
                    new Condition("maxe(A,0,j+1,i)"),
                    new Condition("maxe(A,0,j,i)"),
                    "j = j + 1;",
                    new Position(1650, 1600),
                  ),
                  new Position(1650, 1200),
                ),
                new Condition("A.length - j"),
                new Condition("maxe(A, 0, j, i)"),
                new Condition("j != A.length"),
                false,
                false,
                false,
                new Position(825, 800),
              ),
              new Position(0, 400),
            ),
            new Position(0, 0),
          ),
          [
            new JavaVariable("int j", "LOCAL"),
            new JavaVariable("int i", "LOCAL"),
            new JavaVariable("int[] A", "LOCAL"),
          ],
          [
            new Condition("A != null"),
            new Condition("A.length > 0"),
            new Condition("A.length < 10"),
            new Condition("i >= 0 && i < A.length"),
            new Condition("j >= 0 && j <= A.length"),
          ],
        ),
      ),
    ]),
    predicates: [
      {
        id: "0",
        name: "maxe",
        signature: "maxe(int[] A, int begin, int end, int m)",
        definition:
          "\\forall int q; ((q >= begin && q < end) ==> A[m] >= A[q])",
      },
    ],
  },
  {
    name: "Transaction",
    icon: "account_balance",
    project: new LocalDirectory("", [
      new LocalDiagramFile(
        "transaction.diagram",
        new LocalCBCFormula(
          "Transaction",
          new RootStatement(
            RootStatement.NAME,
            new Condition("true"),
            new Condition(
              "(\\old(balance) + x >= limit ==> balance == \\old(balance) + x) && " +
                "(\\old(balance) + x < limit ==> balance == \\old(balance))",
            ),
            new CompositionStatement(
              "Seq1",
              new Condition("true"),
              new Condition(
                "(\\old(balance) + x >= limit ==> balance == \\old(balance) + x) && " +
                  "(\\old(balance) + x < limit ==> balance == \\old(balance))",
              ),
              new Condition("newBalance == balance + x"),
              new Statement(
                "AssignNewBalance",
                new Condition("true"),
                new Condition("newBalance == balance + x"),
                "newBalance = balance + x;",
                new Position(0, 975),
              ),
              new SelectionStatement(
                "Sel1",
                new Condition("newBalance == balance + x"),
                new Condition(
                  "(\\old(balance) + x >= limit ==> balance == \\old(balance) + x) && " +
                    "(\\old(balance) + x < limit ==> balance == \\old(balance))",
                ),
                [
                  new Condition("newBalance >= limit"),
                  new Condition("newBalance < limit"),
                ],
                [
                  new Statement(
                    "executeTransaction",
                    new Condition(
                      "newBalance == balance + x && newBalance >= limit",
                    ),
                    new Condition(
                      "(\\old(balance) + x >= limit ==> balance == \\old(balance) + x) && " +
                        "(\\old(balance) + x < limit ==> balance == \\old(balance))",
                    ),
                    "balance = newBalance;",
                    new Position(350, 1400),
                  ),
                  new SkipStatement(
                    "Skip1",
                    new Condition(
                      "newBalance == balance + x && newBalance < limit",
                    ),
                    new Condition(
                      "(\\old(balance) + x >= limit ==> balance == \\old(balance) + x) && " +
                        "(\\old(balance) + x < limit ==> balance == \\old(balance))",
                    ),
                    new Position(1225, 1400),
                  ),
                ],
                false,
                new Position(825, 975),
              ),
              new Position(0, 400),
            ),
            new Position(0, 0),
          ),
          [
            new JavaVariable("int limit", "LOCAL"),
            new JavaVariable("int newBalance", "LOCAL"),
            new JavaVariable("int x", "LOCAL"),
            new JavaVariable("int balance", "LOCAL"),
          ],
        ),
      ),
    ]),
  },
  {
    name: "Bubblesort",
    icon: "swap_vert",
    project: new LocalDirectory("", [
      new LocalDiagramFile(
        "bubblesort.diagram",
        new LocalCBCFormula(
          "bubblesort",
          new RootStatement(
            RootStatement.NAME,
            new Condition("true"),
            new Condition("containsOldElements(A, \\old(A)) && sort(A)"),
            new CompositionStatement(
              "Seq1",
              new Condition("true"),
              new Condition("containsOldElements(A, \\old(A)) && sort(A)"),
              new Condition("i==0"),
              new Statement(
                "InitI",
                new Condition("true"),
                new Condition("i==0"),
                "i=0;",
                new Position(-25, 650),
              ),
              new RepetitionStatement(
                "OuterLoop",
                new Condition("i==0"),
                new Condition("containsOldElements(A, \\old(A)) && sort(A)"),
                new CompositionStatement(
                  "OuterLoopSeq",
                  new Condition("partSort(A,i) && i < A.length"),
                  new Condition("partSort(A,i)"),
                  new Condition(
                    "partSort(A,i) && i < A.length && j == A.length-2",
                  ),
                  new Statement(
                    "InitJ",
                    new Condition("partSort(A,i) && i < A.length"),
                    new Condition(
                      "partSort(A,i) && i < A.length && j == A.length-2",
                    ),
                    "j=A.length-2;",
                    new Position(450, 1250),
                  ),
                  new CompositionStatement(
                    "Seq3",
                    new Condition(
                      "partSort(A,i) && i < A.length && j == A.length-2",
                    ),
                    new Condition("partSort(A,i)"),
                    new Condition("partSort(A,i+1)"),
                    new RepetitionStatement(
                      "InnerLoop",
                      new Condition(
                        "partSort(A,i) && i < A.length && j == A.length-2",
                      ),
                      new Condition(
                        "partSort(A,i+1)",
                      ),
                      new CompositionStatement(
                        "InnerLoopSeq",
                        new Condition(
                          "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j+1] <= A[h])) && j>=i",
                        ),
                        new Condition(
                          "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j+1] <= A[h]))",
                        ),
                        new Condition(
                          "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j] <= A[h]))",
                        ),
                        new SelectionStatement(
                          "Sel1",
                          new Condition(
                            "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j+1] <= A[h])) && j>=i",
                          ),
                          new Condition(
                            "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j] <= A[h]))",
                          ),
                          [
                            new Condition("A[j] > A[j+1]"),
                            new Condition("A[j] <= A[j+1]"),
                          ],
                          [
                            new Statement(
                              "Swap",
                              new Condition(
                                "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j+1] <= A[h])) && j>=i & A[j] > A[j+1]",
                              ),
                              new Condition(
                                "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j] <= A[h]))",
                              ),
                              "tmp = A[j]; A[j] = A[j+1]; A[j+1] = tmp;",
                              new Position(425, 2625),
                            ),
                            new SkipStatement(
                              "Skip",
                              new Condition(
                                "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j+1] <= A[h])) && j>=i & A[j] <= A[j+1]",
                              ),
                              new Condition(
                                "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j] <= A[h]))",
                              ),
                              new Position(1250, 2600),
                            ),
                          ],
                          false,
                          new Position(250, 2150),
                        ),
                        new Statement(
                          "DecrementJ",
                          new Condition(
                            "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j] <= A[h]))",
                          ),
                          new Condition(
                            "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j+1] <= A[h]))",
                          ),
                          "j=j-1;",
                          new Position(1550, 2175),
                        ),
                        new Position(600, 1850),
                      ),
                      new Condition("j+1"),
                      new Condition(
                        "partSort(A,i) && (\\forall int h; (j < h && h < A.length ==> A[j+1] <= A[h]))",
                      ),
                      new Condition("j>=i"),
                      false,
                      false,
                      false,
                      new Position(300, 1550),
                    ),
                    new Statement(
                      "IncrementI",
                      new Condition("partSort(A,i+1)"),
                      new Condition("partSort(A,i)"),
                      "i=i+1;",
                      new Position(1650, 1550),
                    ),
                    new Position(1350, 1250),
                  ),
                  new Position(1000, 950),
                ),
                new Condition("A.length-i"),
                new Condition("partSort(A,i)"),
                new Condition("i < A.length"),
                false,
                false,
                false,
                new Position(750, 650),
              ),
              new Position(525, 350),
            ),
            new Position(0, 0),
          ),
          [
            new JavaVariable("int[] A", "LOCAL"),
            new JavaVariable("int i", "LOCAL"),
            new JavaVariable("int j", "LOCAL"),
            new JavaVariable("int tmp", "LOCAL"),
          ],
          [
            new Condition("A!=null"),
            new Condition(
              "(\\forall int m; (0 <= m && m < A.length ==> (\\forall int n; (0 <= n && n < A.length ==> (m != n ==> A[m] != A[n])))))",
            ),
            new Condition("j <= A.length-2 && j >= i"),
            new Condition("i >= 0 && i <= A.length"),
          ],
        ),
      ),
    ]),
    predicates: [
      {
        id: "0",
        name: "partSort",
        signature: "partSort(int[] list, int index)",
        definition:
          "\\forall int k; (0 <= k && k < index ==> (\\forall int m; (k < m && m < list.length ==> list[k] <= list[m])))",
      },
      {
        id: "1",
        name: "sort",
        signature: "sort(int[] list)",
        definition:
          "\\forall int k; (0 <= k && k < list.length-1 ==> list[k] <= list[k+1])",
      },
      {
        id: "2",
        name: "containsOldElements",
        signature: "containsOldElements(int[] list, int[] oldList)",
        definition:
          "\\forall int k; (0 <= k && k < oldList.length ==> (\\exists int z; (0 <= z && z < list.length && list[z] == oldList[k])))",
      },
    ],
  },
];
