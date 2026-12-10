import { nextStatementName, validateStatementName } from "./statement-names";

interface TestNode {
  statement: { name: string };
  parent: TestNode | undefined;
  children: (TestNode | undefined)[];
}

function node(name: string, parent?: TestNode): TestNode {
  const created: TestNode = { statement: { name }, parent, children: [] };
  parent?.children.push(created);
  return created;
}

describe("statement names", () => {
  let root: TestNode;
  let first: TestNode;
  let second: TestNode;

  beforeEach(() => {
    root = node("ROOT");
    first = node("0", root);
    second = node("4", first);
    first.children.push(undefined);
  });

  it("names new statements by type prefix and next free number", () => {
    node("Seq1", second);
    node("seq4", second);
    node("Rep2", second);
    expect(nextStatementName("COMPOSITION", second)).toBe("Seq5");
    expect(nextStatementName("REPETITION", second)).toBe("Rep3");
    expect(nextStatementName("SELECTION", second)).toBe("Sel1");
    expect(nextStatementName("STATEMENT", second)).toBe("Asgn1");
    expect(nextStatementName("SKIP", second)).toBe("Skip1");
  });

  it("starts at 1 without a diagram", () => {
    expect(nextStatementName("COMPOSITION")).toBe("Seq1");
  });

  it("ignores names that only start with a prefix", () => {
    node("Seq2a", second);
    node("Sequence", second);
    expect(nextStatementName("COMPOSITION", second)).toBe("Seq1");
  });

  it("accepts a unique name of letters and digits", () => {
    expect(validateStatementName("loop1", second)).toBeNull();
  });

  it("accepts the node's own current name", () => {
    expect(validateStatementName("4", second)).toBeNull();
  });

  it("rejects empty names and names with other characters", () => {
    expect(validateStatementName("", second)).not.toBeNull();
    expect(validateStatementName("my_loop", second)).not.toBeNull();
    expect(validateStatementName("a b", second)).not.toBeNull();
  });

  it("allows at most 15 characters", () => {
    expect(validateStatementName("abcdefghijklmno", second)).toBeNull();
    expect(validateStatementName("abcdefghijklmnop", second)).not.toBeNull();
  });

  it("rejects duplicates, ignoring case", () => {
    expect(validateStatementName("0", second)).not.toBeNull();
    expect(validateStatementName("root", second)).not.toBeNull();
  });
});
