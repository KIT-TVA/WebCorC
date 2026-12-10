/**
 * Rules for statement names.
 *
 * The backend uses statement names for proof file and folder names, so names
 * are restricted to letters and digits and must be unique within a diagram.
 * Uniqueness ignores case, because Windows and macOS file systems treat
 * "Ab" and "ab" as the same folder.
 */

/** Minimal shape of a statement node needed to walk the diagram tree. */
interface NamedTreeNode {
  statement: { name: string };
  parent: NamedTreeNode | undefined;
  children: (NamedTreeNode | undefined)[];
}

export const STATEMENT_NAME_PATTERN = /^[A-Za-z0-9]+$/;

/** Longest allowed name, so it fits in the statement box header. */
export const STATEMENT_NAME_MAX_LENGTH = 15;

function findRoot(node: NamedTreeNode): NamedTreeNode {
  let current = node;
  while (current.parent) {
    current = current.parent;
  }
  return current;
}

function collectNodes(node: NamedTreeNode, result: NamedTreeNode[]): void {
  result.push(node);
  node.children.forEach((child) => {
    if (child) {
      collectNodes(child, result);
    }
  });
}

/** All statement nodes of the diagram that contains the given node. */
function allNodesOfDiagram(node: NamedTreeNode): NamedTreeNode[] {
  const nodes: NamedTreeNode[] = [];
  collectNodes(findRoot(node), nodes);
  return nodes;
}

/** Prefix of the default name for each non-root statement type. */
export const STATEMENT_NAME_PREFIXES = {
  COMPOSITION: "Seq",
  REPETITION: "Rep",
  SELECTION: "Sel",
  STATEMENT: "Asgn",
  SKIP: "Skip",
  RETURN: "Ret",
} as const;

export type NamedStatementType = keyof typeof STATEMENT_NAME_PREFIXES;

/**
 * The default name for a new statement: its type prefix followed by one more
 * than the highest number already used with that prefix in the diagram,
 * starting at 1 (e.g. Seq1, Seq2, Rep1). Matching ignores case, like the
 * duplicate check.
 * @param type The type of the new statement.
 * @param anyNodeInDiagram Any node of the diagram the new statement is added to.
 */
export function nextStatementName(
  type: NamedStatementType,
  anyNodeInDiagram?: NamedTreeNode,
): string {
  const prefix = STATEMENT_NAME_PREFIXES[type];
  const pattern = new RegExp(`^${prefix}(\\d+)$`, "i");
  let highest = 0;
  if (anyNodeInDiagram) {
    for (const node of allNodesOfDiagram(anyNodeInDiagram)) {
      const match = pattern.exec(node.statement.name);
      if (match) {
        highest = Math.max(highest, Number(match[1]));
      }
    }
  }
  return `${prefix}${highest + 1}`;
}

/**
 * Checks a new name for the given node.
 * @returns An error message, or null if the name is valid.
 */
export function validateStatementName(
  name: string,
  node: NamedTreeNode,
): string | null {
  if (name.length === 0) {
    return "Name must not be empty.";
  }
  if (name.length > STATEMENT_NAME_MAX_LENGTH) {
    return `Name must be at most ${STATEMENT_NAME_MAX_LENGTH} characters.`;
  }
  if (!STATEMENT_NAME_PATTERN.test(name)) {
    return "Only letters and digits are allowed.";
  }
  const lower = name.toLowerCase();
  const duplicate = allNodesOfDiagram(node).find(
    (other) =>
      other !== node && other.statement.name.toLowerCase() === lower,
  );
  if (duplicate) {
    return `Another statement is already named "${duplicate.statement.name}".`;
  }
  return null;
}
