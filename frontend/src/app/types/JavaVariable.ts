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

  equalName(variable: JavaVariable): boolean {
    return this.type == variable.type && this.name == variable.name;
  }

  public toString() {
    return `${this.type} ${this.name}`;
  }
}
