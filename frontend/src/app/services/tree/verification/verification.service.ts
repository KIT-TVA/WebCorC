import { Injectable, inject } from "@angular/core";
import { LocalCBCFormula } from "../../../types/CBCFormula";
import { ProjectService } from "../../project/project.service";
import { TreeService } from "../tree.service";
import { IRootStatement } from "../../../types/statements/root-statement";
import { ConsoleService } from "../../console/console.service";
import { IAbstractStatement } from "../../../types/statements/abstract-statement";
import { AbstractStatementNode } from "../../../types/statements/nodes/abstract-statement-node";
import { GlobalSettingsService } from "../../global-settings.service";
import { ConsoleInfoLine, ConsoleLogGroup } from "../../console/log";

export const VERIFICATION_COMPLETE = "verification complete";

/**
 * Splits a verification log line from the backend websocket ("[HH:mm:ss] message")
 * into its timestamp and message. Lines without a timestamp are returned as message only.
 */
export function parseVerificationLogLine(line: string): {
  timestamp?: string;
  message: string;
} {
  const match = /^(\[\d{2}:\d{2}:\d{2}\])\s(.*)$/s.exec(line.trim());
  return match
    ? { timestamp: match[1], message: match[2] }
    : { message: line.trim() };
}

/** True if the websocket line signals the end of the verification job (with or without timestamp). */
export function isVerificationComplete(line: string): boolean {
  return parseVerificationLogLine(line).message === VERIFICATION_COMPLETE;
}

/** Converts a "[HH:mm:ss]" timestamp into seconds since midnight. */
function timestampToSeconds(timestamp: string): number {
  const [h, m, s] = timestamp.slice(1, -1).split(":").map(Number);
  return h * 3600 + m * 60 + s;
}

/** Formats a duration in seconds as e.g. "42s", "3m 5s" or "1h 2m 3s". */
export function formatDuration(totalSeconds: number): string {
  const h = Math.floor(totalSeconds / 3600);
  const m = Math.floor((totalSeconds % 3600) / 60);
  const s = totalSeconds % 60;
  if (h > 0) return `${h}h ${m}m ${s}s`;
  if (m > 0) return `${m}m ${s}s`;
  return `${s}s`;
}

/**
 * Service to distribute the verification result from the http response to the tree service.
 * @see TreeService
 */
@Injectable({
  providedIn: "root",
})
export class VerificationService {
  private projectService = inject(ProjectService);
  private treeService = inject(TreeService);
  private consoleService = inject(ConsoleService);
  private globalSettingsService = inject(GlobalSettingsService);

  /** Inserted by Angular inject() migration for backwards compatibility */
  constructor(...args: unknown[]);

  constructor() {}

  /** Backend timestamp of "verification initialized" per console group, used for the total duration. */
  private initializedAt = new WeakMap<ConsoleLogGroup, string>();

  public beginVerificationLog() {
    const group = this.consoleService.addGroup();
    this.consoleService.setGroupStatus(group, "RUNNING");
    return group;
  }

  public verifyInfo(group: ConsoleLogGroup, msg: string) {
    const { timestamp, message } = parseVerificationLogLine(msg);
    const withTimestamp = (text: string) =>
      timestamp ? `${timestamp} ${text}` : text;

    switch (message) {
      case "verification started":
        this.consoleService.addLineToGroup(group, new ConsoleInfoLine(withTimestamp("Verification started.")));
        this.consoleService.beginLoading("verifying");
        break;
      case "verification initialized":
        if (timestamp) {
          this.initializedAt.set(group, timestamp);
        }
        this.consoleService.addLineToGroup(group, new ConsoleInfoLine(withTimestamp("Verification initialized.")));
        break;
      case VERIFICATION_COMPLETE: {
        const start = this.initializedAt.get(group);
        let text = "Verification completed.";
        if (start && timestamp) {
          // Add a day if the verification ran past midnight
          const seconds =
            (timestampToSeconds(timestamp) - timestampToSeconds(start) + 86400) % 86400;
          text = `Verification completed in ${formatDuration(seconds)}.`;
        }
        this.consoleService.addLineToGroup(group, new ConsoleInfoLine(withTimestamp(text)));
        break;
      }
      default:
        this.consoleService.addLineToGroup(group, new ConsoleInfoLine(withTimestamp(message)));
        break;
    }
  }

  public async next(
    group: ConsoleLogGroup,
    formula: LocalCBCFormula,
    urn: string,
  ) {
    this.consoleService.finishLoading();
    if (formula.statement) {
      const currentFormula = await this.projectService.getFileContent(urn);
      const currentStatements = this.treeService.getStatementsFromFormula(
        currentFormula as LocalCBCFormula,
      );
      const newStatements = this.treeService.getStatementsFromFormula(formula);
      // The statements should be in the same order, since the structure should be unchanged.
      currentStatements.forEach((stmt, index) => {
        stmt.isProven = newStatements[index]?.isProven;
        stmt.nodeState = newStatements[index]?.isProven ? "verified" : "failed";
      });
      if (
        (currentFormula as LocalCBCFormula).statement &&
        formula.statement.type == "ROOT" &&
        (formula.statement as IRootStatement).statement?.isProven
      ) {
        (currentFormula as LocalCBCFormula).statement!.isProven = true;
        (currentFormula as LocalCBCFormula).statement!.nodeState = "verified";
      }
      this.projectService.syncLocalFileContent(urn, currentFormula);
    }
    this.globalSettingsService.isVerifying = false;
    if (formula.isProven) {
      this.consoleService.addLineToGroup(
        group,
        new ConsoleInfoLine(
          `Verification successful: The formula "${formula.name}" is verified.`,
          "pi pi-check-circle",
        ),
      );
      this.consoleService.setGroupStatus(group, "SUCCESS");
    } else {
      this.consoleService.addLineToGroup(
        group,
        new ConsoleInfoLine(
          `Verification failed: The formula "${formula.name}" could not be (completely) verified.`,
          "pi pi-times-circle",
        ),
      );
      this.consoleService.setGroupStatus(group, "FAIL");
    }
  }

  /**
   * Handle verification result for a single statement and its subtree
   * @param formula The formula returned from backend verification
   * @param statementNode The statement node that was verified
   * @param urn urn of the file being verified
   */
  public async nextStatement(
    group: ConsoleLogGroup,
    formula: LocalCBCFormula,
    statementNode: AbstractStatementNode,
  ) {
    this.consoleService.finishLoading();

    if (!formula.statement) {
      this.consoleService.addLineToGroup(
        group,
        new ConsoleInfoLine(
          `Verification failed: No statement in response for "${statementNode.statement.name}".`,
          "pi pi-times-circle",
        ),
      );
      this.consoleService.setGroupStatus(group, "FAIL");
      return;
    }

      const tempFormula = this.treeService.createTempFormulaFromNode(statementNode);
      const currentStatements =
          this.treeService.getStatementsFromFormula(tempFormula);
      const newStatements = this.treeService.getStatementsFromFormula(formula);

      currentStatements.forEach((stmt, i) => {
          const proven = newStatements[i]?.isProven ?? false;
          stmt.isProven = proven;
          stmt.nodeState = proven ? "verified" : "failed";
      });

      if (
          formula.statement.type === "ROOT" &&
          (formula.statement as IRootStatement).statement?.isProven
      ) {
          currentStatements[0].isProven = true;
          currentStatements[0].nodeState = "verified";
          console.log("verify root")
      }

      this.treeService.refreshNodes();

    // Show success/failure message
    if (formula.isProven) {
      this.consoleService.addLineToGroup(
        group,
        new ConsoleInfoLine(
          `Verification successful: The statement "${statementNode.statement.name}" and its subtree are verified.`,
          "pi pi-check-circle",
        ),
      );
      this.consoleService.setGroupStatus(group, "SUCCESS");
    } else {
      this.consoleService.addLineToGroup(
        group,
        new ConsoleInfoLine(
          `Verification failed: The statement "${statementNode.statement.name}" or its subtree could not be (completely) verified.`,
          "pi pi-times-circle",
        ),
      );
      this.consoleService.setGroupStatus(group, "FAIL");
    }
  }

  abort(urn: string) {
    this.globalSettingsService.isVerifying = false;
  }
}
