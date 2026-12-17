import {
  Component,
  ElementRef,
  EventEmitter,
  Input,
  OnDestroy,
  Output,
  signal,
  ViewChild,
  inject,
} from "@angular/core";

import { MatGridListModule } from "@angular/material/grid-list";
import { Refinement } from "../../../../types/refinement";
import { MatFormFieldModule } from "@angular/material/form-field";
import { MatInputModule } from "@angular/material/input";
import { FormsModule } from "@angular/forms";
import { ConditionEditorComponent } from "../../condition/condition-editor/condition-editor.component";
import { TreeService } from "../../../../services/tree/tree.service";
import { MatIconModule } from "@angular/material/icon";
import { MatDrawer, MatSidenavModule } from "@angular/material/sidenav";
import { MatButtonModule } from "@angular/material/button";
import { MatExpansionModule } from "@angular/material/expansion";
import { MatListModule } from "@angular/material/list";
import { AbstractStatementNode } from "../../../../types/statements/nodes/abstract-statement-node";
import { HandleComponent } from "ngx-vflow";
import { GridTileBorderDirective } from "../../../../directives/grid-tile-border.directive";
import { Card } from "@openng/optimus-ui/card";
import {
  Button,
  ButtonDirective,
  ButtonIcon,
  ButtonLabel,
} from "@openng/optimus-ui/button";
import { Toolbar } from "@openng/optimus-ui/toolbar";
import { GlobalSettingsService } from "../../../../services/global-settings.service";
import { NetworkJobService } from "../../../../services/tree/network/network-job.service";
import { ProjectService } from "../../../../services/project/project.service";
import { AsyncPipe } from "@angular/common";
import { AiChatService } from "../../../../services/ai-chat/ai-chat.service";
import { SimpleStatementNode } from "../../../../types/statements/nodes/simple-statement-node";
import { RootStatement } from "../../../../types/statements/root-statement";
import {
  STATEMENT_NAME_MAX_LENGTH,
  validateStatementName,
} from "../../../../types/statements/statement-names";
import { InputText } from "@openng/optimus-ui/inputtext";

export const STATEMENT_BOTTOM_SPACE_PX = 56;

/**
 * Component to present the statements.
 * This component is only to show the statement given.
 * It is used as the template for the statements.
 * This is not the (super) type Refinement.
 */
@Component({
  selector: "app-statement-base",
  host: { "[style.padding-bottom.px]": "bottomSpace" },
  imports: [
    MatGridListModule,
    MatFormFieldModule,
    MatInputModule,
    FormsModule,
    ConditionEditorComponent,
    MatIconModule,
    MatSidenavModule,
    MatButtonModule,
    MatExpansionModule,
    MatListModule,
    HandleComponent,
    GridTileBorderDirective,
    Card,
    Button,
    Toolbar,
    ButtonDirective,
    ButtonIcon,
    ButtonLabel,
    AsyncPipe,
    InputText,
  ],
  templateUrl: "./statement.component.html",
  styleUrl: "./statement.component.css",
  standalone: true,
})
export class StatementComponent implements OnDestroy {
  private treeService = inject(TreeService);
  private aiChatService = inject(AiChatService);
  globalSettingsService = inject(GlobalSettingsService);
  private networkTreeService = inject(NetworkJobService);
  private projectService = inject(ProjectService);

  private static readonly EDITOR_CONTAINER_EXPANSION_TRIGGER = 150;
  private static readonly EDITOR_CONTAINER_EXPANSION = 200;

  @Input() public refinement!: Refinement;
  @Input() public hideSourceHandle = false;
  @Input() public hideTargetHandle = false;
  @Input({ required: true }) _node!: AbstractStatementNode;
  @Input() public icon = "pi pi-circle";

  @Output() delete = new EventEmitter();

  @ViewChild("preconditionDrawer") private preconditionDrawer!: MatDrawer;
  @ViewChild("postconditionDrawer") private postconditionDrawer!: MatDrawer;
  @ViewChild("preconditionDiv") private preconditionDivRef!: ElementRef;
  @ViewChild("postconditionDiv") private postconditionDivRef!: ElementRef;

  @ViewChild("nameInput") private nameInput?: ElementRef<HTMLInputElement>;
  @ViewChild("nameEditor") private nameEditor?: ElementRef<HTMLElement>;

  /** The statement whose name editor is currently open, if any. */
  private static activeNameEditor: StatementComponent | undefined;

  public isVerifying = signal(false);
  public isEditingName = signal(false);
  public nameDraft = signal("");
  public nameError = signal<string | null>(null);
  protected readonly nameMaxLength = STATEMENT_NAME_MAX_LENGTH;
  protected readonly bottomSpace = STATEMENT_BOTTOM_SPACE_PX;

  /** Inserted by Angular inject() migration for backwards compatibility */
  constructor(...args: unknown[]);

  constructor() {}

  public deleteRefinement(): void {
    this.treeService.deleteStatementNode(this._node);
    this.delete.emit();
  }

  public onEditableContentChanged(): void {
    this.treeService.markSubtreeUnverified(this._node);
  }

  public toggleConditionEditorView(postcondition: boolean): void {
    let drawer = this.preconditionDrawer;
    let editorRef = this.preconditionDivRef;
    if (postcondition) {
      drawer = this.postconditionDrawer;
      editorRef = this.postconditionDivRef;
    }

    if (drawer.opened) {
      drawer.toggle();
      editorRef.nativeElement.style.width = "50px";
    } else {
      editorRef.nativeElement.style.width = "";
      drawer.toggle();
    }
  }

  /** The root is always named ROOT and cannot be renamed. */
  public get isNameEditable(): boolean {
    return this._node.statement.type !== RootStatement.TYPE;
  }

  public startNameEdit(): void {
    if (!this.isNameEditable) {
      return;
    }
    // Only one name editor may be open at a time.
    if (
      StatementComponent.activeNameEditor &&
      StatementComponent.activeNameEditor !== this
    ) {
      StatementComponent.activeNameEditor.finishNameEditOnOutsideClick();
    }
    StatementComponent.activeNameEditor = this;
    this.nameDraft.set(this._node.statement.name);
    this.nameError.set(null);
    this.isEditingName.set(true);
    // Capture phase, so canvas handlers that stop propagation can't swallow the event.
    document.addEventListener("pointerdown", this.onDocumentPointerDown, true);
    // Focus the input once it has been rendered.
    setTimeout(() => this.nameInput?.nativeElement.select());
  }

  public onNameInput(value: string): void {
    this.nameDraft.set(value);
    this.nameError.set(validateStatementName(value.trim(), this._node));
  }

  public commitNameEdit(): void {
    if (!this.isEditingName()) {
      return;
    }
    const name = this.nameDraft().trim();
    const error = validateStatementName(name, this._node);
    if (error) {
      this.nameError.set(error);
      return;
    }
    this._node.statement.name = name;
    this.endNameEdit();
  }

  public cancelNameEdit(): void {
    this.endNameEdit();
  }

  public ngOnDestroy(): void {
    this.endNameEdit();
  }

  /**
   * Clicking anywhere outside the name editor closes it: a valid name is saved,
   * an invalid one is discarded.
   */
  private readonly onDocumentPointerDown = (event: PointerEvent): void => {
    const editor = this.nameEditor?.nativeElement;
    if (editor && event.target instanceof Node && editor.contains(event.target)) {
      return;
    }
    this.finishNameEditOnOutsideClick();
  };

  private finishNameEditOnOutsideClick(): void {
    if (!this.isEditingName()) {
      return;
    }
    const name = this.nameDraft().trim();
    if (validateStatementName(name, this._node) === null) {
      this._node.statement.name = name;
    }
    this.endNameEdit();
  }

  private endNameEdit(): void {
    this.isEditingName.set(false);
    this.nameError.set(null);
    document.removeEventListener("pointerdown", this.onDocumentPointerDown, true);
    if (StatementComponent.activeNameEditor === this) {
      StatementComponent.activeNameEditor = undefined;
    }
  }

  public getStatementSeverity(
    node: AbstractStatementNode,
  ): "success" | "secondary" | "warn" {
    switch (node.statement.nodeState) {
      case "verified":
        return "success";
      case "failed":
        return "warn";
      case "unverified":
        return "secondary";
    }
  }

  public verifyStatement(): void {
    if (this.isVerifying()) {
      return;
    }
    this.isVerifying.set(true);

    // Finalize statements first
    this.treeService.finalizeStatements();

    // Create temporary formula from this node
    const tempFormula = this.treeService.createTempFormulaFromNode(this._node);

    // Verify the statement
    this.networkTreeService.verifyStatement(
      tempFormula,
      this._node,
      this.projectService.projectId,
      this.treeService.urn,
      () => {
        this.isVerifying.set(false);
      },
    );
  }

  public synthesizeWithAi(): void {
    const pre = this._node.precondition.getValue().condition;
    const post = this._node.postcondition.getValue().condition;
    const variables = this.treeService.rootFormula?.javaVariables ?? [];
    const isLoopUpdate = this._node.statement.type === "REPETITION";
    const synthesisTarget =
      this._node.statement.type === "STATEMENT"
        ? (this._node as SimpleStatementNode).programStatement
        : undefined;
    this.aiChatService.setSynthesisTarget(synthesisTarget);
    this.aiChatService.setSynthesisStatementName(this._node.statement.name);
    this.aiChatService.addSynthesisPrompt(variables, pre, post, isLoopUpdate);
  }

  public get showSynthesisButton(): boolean {
    if (this._node.statement.type === "SKIP") return false;
    return this._node.children.filter((c) => c !== undefined).length === 0;
  }

  compactButton = {
    root: {
      sm: {
        paddingX: "0.2rem",
      },
      paddingX: "0px",
    },
    button: {
      paddingX: "0px",
      root: {
        sm: {
          paddingX: "0px",
        },
      },
    },
  };
}
