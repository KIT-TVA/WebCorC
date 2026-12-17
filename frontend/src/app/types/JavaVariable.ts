export type JavaVariableKind = "LOCAL" | "RETURN" | "GLOBAL";

export interface IJavaVariable {
  type: string;
  name: string;
  kind: JavaVariableKind;
}

/**
 * Class for representing java variables
 * and ensuring signatures are unique
 */
export class JavaVariable implements IJavaVariable {
  public type: string;
  public name: string;
  public kind: JavaVariableKind;

  constructor(type: string, name: string, kind: JavaVariableKind);
  constructor(typeAndVariable: string, kind: JavaVariableKind);

  constructor(
      firstArgument: string,
      secondArgument: string | JavaVariableKind,
      kind?: JavaVariableKind
  ) {
    if (kind !== undefined) {
      this.type = firstArgument;
      this.name = secondArgument;
      this.kind = kind;
    } else {
      const parts = firstArgument.trim().split(/\s+/);
      if (parts.length < 2) {
        throw new Error(
            `Invalid typeAndName format '${firstArgument}'. Expected formmat 'Type name'`,
        );
      }
      this.type = parts[0];
      this.name = parts[1];
      this.kind = secondArgument as JavaVariableKind;
    }
  }

  /** Whether the text consists of exactly a type and a name, e.g. "int x" */
  public static isValidDeclaration(declaration: string): boolean {
    return /^\S+\s+\S+$/.test(declaration.trim());
  }

  /**
   * Create a variable from user input or a stored diagram.
   * A declaration without a recognizable type is kept unchanged as the name,
   * so that it stays visible and can be corrected instead of getting lost.
   */
  public static fromDeclaration(
    declaration: string,
    kind: JavaVariableKind,
  ): JavaVariable {
    return JavaVariable.isValidDeclaration(declaration)
      ? new JavaVariable(declaration, kind)
      : new JavaVariable("", declaration.trim(), kind);
  }

  equalName(variable: JavaVariable): boolean {
    return this.type == variable.type && this.name == variable.name;
  }

  public toString() {
    return this.type ? `${this.type} ${this.name}` : this.name;
  }
}
