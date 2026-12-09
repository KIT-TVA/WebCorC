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
export const STATEMENT_NAME_MAX_LENGTH = 12;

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

/**
 * The next default name for a new statement: one more than the highest
 * purely numeric name in the diagram, starting at 0.
 * @param anyNodeInDiagram Any node of the diagram the new statement is added to.
 */
export function nextStatementNumber(anyNodeInDiagram?: NamedTreeNode): string {
  if (!anyNodeInDiagram) {
    return "0";
  }
  let highest = -1;
  for (const node of allNodesOfDiagram(anyNodeInDiagram)) {
    const name = node.statement.name;
    if (/^\d+$/.test(name)) {
      highest = Math.max(highest, Number(name));
    }
  }
  return String(highest + 1);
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
