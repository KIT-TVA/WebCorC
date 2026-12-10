import { CompositionStatementNode } from "./composition-statement-node";
import {
  CompositionStatement,
  ICompositionStatement,
} from "../composition-statement";
import { RepetitionStatementNode } from "./repetition-statement-node";
import {
  IRepetitionStatement,
  RepetitionStatement,
} from "../repetition-statement";
import { SelectionStatementNode } from "./selection-statement-node";
import {
  ISelectionStatement,
  SelectionStatement,
} from "../selection-statement";
import { SkipStatementNode } from "./skip-statement-node";
import { SimpleStatementNode } from "./simple-statement-node";
import { IStatement, Statement } from "../simple-statement";
import {
  AbstractStatement,
  IAbstractStatement,
  StatementType,
} from "../abstract-statement";
import { AbstractStatementNode } from "./abstract-statement-node";
import { SkipStatement } from "../strong-weak-statement";
import { Condition, ICondition } from "../../condition/condition";
import { RootStatementNode } from "./root-statement-node";
import { RootStatement } from "../root-statement";
import { nextStatementName } from "../statement-names";
import { IPosition } from "../../position";
import { BehaviorSubject } from "rxjs";

export function statementNodeUtils(
  statement: IAbstractStatement,
  parent?: AbstractStatementNode,
) {
  switch (statement.type) {
    case "ROOT":
      return new RootStatementNode(statement as RootStatement, parent);
    case "COMPOSITION":
      return new CompositionStatementNode(
        statement as ICompositionStatement,
        parent,
      );
    case "REPETITION":
      return new RepetitionStatementNode(
        statement as IRepetitionStatement,
        parent,
      );
    case "SELECTION":
      return new SelectionStatementNode(
        statement as ISelectionStatement,
        parent,
      );
    case "SKIP":
      return new SkipStatementNode(statement as ISelectionStatement, parent);
    case "STATEMENT":
      return new SimpleStatementNode(statement as IStatement, parent);
    default:
      return new AbstractStatementNode(statement, parent);
  }
}

export function createEmptyStatementNode(
  type: StatementType,
  parent?: AbstractStatementNode,
) {
  let position: IPosition = {
    xinPx: 0,
    yinPx: 0,
  };
  if (parent?.position()) {
    position = {
      xinPx: parent?.position().xinPx + 300,
      yinPx: parent?.position().yinPx + 300,
    };
  }
  switch (type) {
    case "ROOT":
      return new RootStatementNode(
        new RootStatement(
          RootStatement.NAME,
          new Condition(""),
          new Condition(""),
          undefined,
          position,
        ),
        parent,
      );
    case "STATEMENT":
      return new SimpleStatementNode(
        new Statement(
          nextStatementName("STATEMENT", parent),
          new Condition(""),
          new Condition(""),
          "",
          position,
        ),
        parent,
      );
    case "SKIP":
      return new SkipStatementNode(
        new SkipStatement(
          nextStatementName("SKIP", parent),
          new Condition(""),
          new Condition(""),
          position,
        ),
        parent,
      );
    case "SELECTION":
      return new SelectionStatementNode(
        new SelectionStatement(
          nextStatementName("SELECTION", parent),
          new Condition(""),
          new Condition(""),
          [],
          [],
          false,
          position,
        ),
        parent,
      );
    case "COMPOSITION":
      return new CompositionStatementNode(
        new CompositionStatement(
          nextStatementName("COMPOSITION", parent),
          new Condition(""),
          new Condition(""),
          new Condition(""),
          undefined,
          undefined,
          position,
        ),
        parent,
      );
    case "REPETITION":
      return new RepetitionStatementNode(
        new RepetitionStatement(
          nextStatementName("REPETITION", parent),
          new Condition(""),
          new Condition(""),
          undefined,
          new Condition(""),
          new Condition(""),
          new Condition(""),
          false,
          false,
          false,
          position,
        ),
        parent,
      );
    case "RETURN":
      return new AbstractStatementNode(
        new AbstractStatement(
          nextStatementName("RETURN", parent),
          "RETURN",
          new Condition(""),
          new Condition(""),
          position,
        ),
        parent,
      );
  }
}

export function disconnectNodes(
  parent: AbstractStatementNode,
  child: AbstractStatementNode,
) {
  child.overridePostcondition(
    new BehaviorSubject<ICondition>(new Condition(child.postcondition.getValue().condition)),
  );
  child.overridePrecondition(
    new BehaviorSubject<ICondition>(new Condition(child.precondition.getValue().condition)),
  );
  parent.deleteChild(child);
  child.parent = undefined;
}
