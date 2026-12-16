import {
  HttpClient,
  HttpErrorResponse,
  HttpHeaders,
  HttpParams,
} from "@angular/common/http";
import { Injectable, inject } from "@angular/core";
import { ICBCFormula, LocalCBCFormula } from "../../../types/CBCFormula";
import { environment } from "../../../../environments/environment";
import { catchError, EMPTY, map, Observable, of, tap, throwError } from "rxjs";
import {
  isVerificationComplete,
  VerificationService,
} from "../verification/verification.service";
import { ConsoleService } from "../../console/console.service";
import { ProjectService } from "../../project/project.service";
import { CbcFormulaMapperService } from "../../project/mapper/cbc-formula-mapper.service";
import { WebSocketService } from "./websocket";
import { PredicateService } from "../../predicates/predicate.service";
import { ApiDiagramFile, ApiDirectory, LocalDiagramFile, LocalDirectory } from "../../project/types/api-elements";
import { AbstractStatementNode } from "../../../types/statements/nodes/abstract-statement-node";
import { TreeService } from "../tree.service";
import { ExportType } from "../../../components/toolbar/export-button/export-button.component";

/**
 * The Service to send the editor contents over the network to the backend for verification or code generation.
 * @see AppComponent
 * @see EditorComponent
 */
@Injectable({
  providedIn: "root",
})
export class NetworkJobService {
  private readonly http = inject(HttpClient);
  private readonly mapper = inject(CbcFormulaMapperService);
  private readonly verificationService = inject(VerificationService);
  private readonly consoleService = inject(ConsoleService);
  private readonly projectService = inject(ProjectService);
  private readonly treeService = inject(TreeService);
  private readonly predicateService = inject(PredicateService);

  private static readonly verifyPath = "/editor/verify";
  private static readonly verifyWebSocketPath = "/ws/verify/";
  private static readonly verifyResultPath = "/editor/jobs/";
  private static readonly generatePath = "/editor/javaGen";
  private static readonly exportPath = "/editor/export";

  /** Inserted by Angular inject() migration for backwards compatibility */
  constructor(...args: unknown[]);

  constructor() {}

  /**
   * Verify the given arguments via the backend with key
   * @param root The root refinement to verify
   * @param projectId The id of the project, is used to give backend more context in form of the helper.key in the project
   * @param urn urn of the file being verified, used to update the file in the project with the verification result
   */
  public verify(
    root: LocalCBCFormula | undefined,
    projectId: string | undefined,
    urn: string,
  ) {
    let params = new HttpParams();

    if (projectId) {
      params = params.set("projectId", projectId);
    }

    const content = root
      ? new ApiDiagramFile("", this.mapper.exportFormula(root), "file").content
      : undefined;
    if (content) {
      content.predicates = this.predicateService.getPredicates();
    }

    this.http
      .post<string>(
        environment.apiUrl + NetworkJobService.verifyPath,
        content,
        {
          params: params,
        },
      )
      .pipe(
        catchError((error: HttpErrorResponse): Observable<string> => {
          console.log(error);
          this.consoleService.addErrorResponse(
            error,
            `Verification failed: ${error.error._embedded.errors[0].message}`,
          );
          this.verificationService.abort(urn);
          return of();
        }),
      )
      .subscribe((uuid: string) => {
        const ws = new WebSocketService(
          environment.apiUrl + NetworkJobService.verifyWebSocketPath + uuid,
        );
        const consoleGroup = this.verificationService.beginVerificationLog();
        ws.messages$.subscribe((msg: string) => {
          if (isVerificationComplete(msg)) {
            ws.disconnect();
            this.http
              .get<ICBCFormula>(
                environment.apiUrl + NetworkJobService.verifyResultPath + uuid,
              )
              .pipe(map((formula) => this.mapper.importFormula(formula)))
              .subscribe((formula: LocalCBCFormula) => {
                this.verificationService.next(consoleGroup, formula, urn);
                this.projectService.downloadWorkspace();
              });
          }
          this.verificationService.verifyInfo(consoleGroup, msg);

          //TODO: consoleService needs an endpoint for non-errors
        });
      });
  }

  /**
   * Verify a single statement and its subtree via the backend
   * @param formula The temporary formula containing the statement to verify
   * @param statementNode The statement node being verified
   * @param projectId The id of the project
   * @param urn urn of the file being verified
   * @param onComplete Callback to execute when verification completes (success or error)
   */
  public verifyStatement(
    formula: LocalCBCFormula,
    statementNode: AbstractStatementNode,
    projectId: string | undefined,
    urn: string,
    onComplete: () => void,
  ) {
    let params = new HttpParams();

    if (projectId) {
      params = params.set("projectId", projectId);
    }

    const content = formula
      ? new ApiDiagramFile("", this.mapper.exportFormula(formula), "file")
          .content
      : undefined;
    if (content) {
      content.predicates = this.predicateService.getPredicates();
    }

    this.http
      .post<string>(
        environment.apiUrl + NetworkJobService.verifyPath,
        content,
        {
          params: params,
        },
      )
      .pipe(
        catchError((error: HttpErrorResponse): Observable<string> => {
          // Handle 500 and other errors
          console.log(error);
          if (error.status === 500 || error.status >= 400) {
            // Mark statement as unverified
            statementNode.statement.isProven = false;
            statementNode.statement.nodeState = "failed";
            console.log("Check for root fail " + statementNode.statement.name);
            this.treeService.refreshNodes();
            this.consoleService.addErrorResponse(
              error,
              `Verification failed for statement "${statementNode.statement.name}": ${error.error._embedded.errors[0].message}`,
            );
            onComplete();
            return of();
          }
          this.consoleService.addErrorResponse(
            error,
            `Verification failed for statement "${statementNode.statement.name}": ${error.error._embedded.errors[0].message}`,
          );
          onComplete();
          return of();
        }),
      )
      .subscribe((uuid: string) => {
        if (!uuid) {
          // Empty UUID means error was handled in catchError
          return;
        }
        const ws = new WebSocketService(
          environment.apiUrl + NetworkJobService.verifyWebSocketPath + uuid,
        );
        const consoleGroup = this.verificationService.beginVerificationLog();
        ws.messages$.subscribe((msg: string) => {
          if (isVerificationComplete(msg)) {
            ws.disconnect();
            this.http
              .get<ICBCFormula>(
                environment.apiUrl + NetworkJobService.verifyResultPath + uuid,
              )
              .pipe(map((formula) => this.mapper.importFormula(formula)))
              .subscribe((formula: LocalCBCFormula) => {
                this.verificationService.nextStatement(
                  consoleGroup,
                  formula,
                  statementNode,
                );
                onComplete();
              });
          }
          this.verificationService.verifyInfo(consoleGroup, msg);
        });
      });
  }

  /**
   * Use the backend to generate code based on the refinements
   * @param root The root refinement used to generate the code
   * @param projectId The id of the project, is used to give backend more context in form of the helper.key in the project
   */
  public generateCode(
    root: LocalCBCFormula | undefined,
    projectId?: string | undefined,
  ) {
    let params = new HttpParams();

    if (projectId) {
      params = params.set("projectId", projectId);
    }

    this.http
      .post(
        environment.apiUrl + NetworkJobService.generatePath,
        root ? this.mapper.exportFormula(root) : undefined,
        {
          params: params,
          responseType: "text" as const,
        },
      )
      .pipe(map((string) => string))
      .pipe(
        catchError((error: HttpErrorResponse): Observable<string> => {
          this.consoleService.addErrorResponse(
            error,
            "Java code generation failed",
          );
          return of();
        }),
      )
      .subscribe((code) => {
        const blob = new Blob([code], { type: "text/plain" });
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement("a");
        a.href = url;
        a.download = root?.name + ".java";
        a.click();
        window.URL.revokeObjectURL(url);
      });
  }

  public export(exportType: ExportType): Observable<Blob> {
  const exportedProject = this.projectService.export();

  if (!exportedProject) {
    return throwError(() => new Error("No diagram found for export."));
  }

  const structureJson = JSON.stringify(exportedProject, null, 2);
  const filename = this.projectService.projectName;

  const params = new HttpParams()
    .set('exportType', exportType);

  return this.http
    .post(
      environment.apiUrl + NetworkJobService.exportPath,
      structureJson,
      {
        headers: new HttpHeaders({
          'Content-Type': 'application/json'
        }),
        params: params,
        responseType: "blob",
      }
    )
    .pipe(
      tap((fileBlob: Blob) => {
        const extension = exportType;
        const url = window.URL.createObjectURL(fileBlob);
        const a = document.createElement("a");
        a.href = url;
        a.download = `${filename}.${extension}`;
        a.click();
        window.URL.revokeObjectURL(url);
      }),
      catchError((error: HttpErrorResponse): Observable<Blob> => {
        if (error.error instanceof Blob) {
          error.error.text().then(text => console.error('Backend error:', text));
        }

        this.consoleService.addErrorResponse(
          error,
          `${exportType.toUpperCase()} export failed`
        );
        return EMPTY;
      })
    );
  }
}

