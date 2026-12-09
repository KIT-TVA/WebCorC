import { nextStatementNumber, validateStatementName } from "./statement-names";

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

  it("numbers new statements after the highest number in the diagram", () => {
    expect(nextStatementNumber(second)).toBe("5");
  });

  it("starts at 0 without a diagram or numeric names", () => {
    expect(nextStatementNumber()).toBe("0");
    expect(nextStatementNumber(node("ROOT"))).toBe("0");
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

  it("allows at most 12 characters", () => {
    expect(validateStatementName("abcdefghijkl", second)).toBeNull();
    expect(validateStatementName("abcdefghijklm", second)).not.toBeNull();
  });

  it("rejects duplicates, ignoring case", () => {
    expect(validateStatementName("0", second)).not.toBeNull();
    expect(validateStatementName("root", second)).not.toBeNull();
  });
});
