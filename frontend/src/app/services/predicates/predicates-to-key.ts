import { ProjectPredicate } from "../../types/ProjectPredicate";

/** Project path of the KeY file generated from the project's predicates. */
export const GENERATED_PREDICATES_URN = "include/generatedPredicates.key";

/**
 * Converts project predicates into the content of a KeY file
 * (\predicates declarations plus one \rules taclet per predicate).
 *
 * Kept free of Angular dependencies so it can also be used outside the app,
 * e.g. by the CI script that verifies the example programs.
 */
export function predicatesToKeY(predicates: ProjectPredicate[]): string {
  let result = "\\predicates {\n";
  for (const predicate of predicates) {
    result += `${predicate.name}(${signatureWithOnlyTypes(predicate.signature)});\n`;
  }
  result += "}\n";
  result += "\\rules {\n";
  for (const predicate of predicates) {
    result += `${predicate.name} {\n`;
    const signatureTokens = parseSignatureTokens(predicate.signature);
    const notFreeVariables = parseBoundVariables(predicate.definition);
    for (let i = 0; i < signatureTokens.length; i++) {
      result += `\\schemaVar \\term ${signatureTokens[i]};\n`;
    }
    notFreeVariables.forEach((variable) => {
      result += `\\schemaVar \\variable ${variable};\n`;
    });
    result += `\\find(${predicate.name}(${signatureWithOnlyNames(predicate.signature)}))\n`;
    const signatureNames = extractNamesFromSignatureTokens(
      signatureTokens,
    ).filter((n) => n.length > 0);
    const boundVarNames = extractNamesFromSignatureTokens(
      notFreeVariables,
    ).filter((n) => n.length > 0);
    const conditions: string[] = [];
    boundVarNames.forEach((boundVar) => {
      signatureNames.forEach((sigVar) => {
        conditions.push(`\\notFreeIn(${boundVar}, ${sigVar})`);
      });
    });
    if (conditions.length > 0) {
      result += `\\varcond (${conditions.join(", ")})\n`;
    }
    //Replace .length with length() and
    result += `\\replacewith (${predicate.definition
      .replace(/(^|\s|;|\()(\w+)\.length(?=\s|;|\+|-|\)|$)/g, "$1length($2)")
      .replace(/==>/g, "->")
      .replace(/&&/g, "&")
      .replace(/\|\|/g, "|")
      .replace(/==/g, "=")})\n`;
    result += "\\heuristics(simplify)\n};\n";
  }
  result += "}\n";
  return result;
}

function parseBoundVariables(definition: string) {
  const allTokens = definition.split(RegExp(/\\forall|\\exists/gm));
  const tokens: string[] = [];
  // eg "\forall @private @whatnot int k; if (k < 4 && [...]" will return "@private @whatnot int k"
  allTokens.forEach((expression, index) => {
    if (expression.length > 0 && index > 0) {
      const split = expression.split(";", 1);
      tokens.push(split[0]);
    }
  });
  return tokens;
}

function parseSignatureTokens(signature: string) {
  const firstSplit = signature.indexOf("(");
  const lastSplit = signature.indexOf(")");
  const splitSignature = signature.substring(firstSplit + 1, lastSplit);
  return splitSignature.split(RegExp(/, |,/gm)).map((token) => token.trim());
}

function extractNamesFromSignatureTokens(signatureTokens: string[]) {
  return signatureTokens.map((expression) => {
    return expression.split(" ").pop()?.trim() ?? expression.trim();
  });
}

function extractTypesFromSignatureTokens(signatureTokens: string[]) {
  return signatureTokens.map((expression) => {
    return expression.split(" ").shift()?.trim() ?? expression.trim();
  });
}

function signatureWithOnlyNames(signature: string) {
  return extractNamesFromSignatureTokens(parseSignatureTokens(signature)).reduce(
    (prev = "", current) => prev + ", " + current,
  );
}

function signatureWithOnlyTypes(signature: string) {
  return extractTypesFromSignatureTokens(parseSignatureTokens(signature)).reduce(
    (prev = "", current) => prev + ", " + current,
  );
}
