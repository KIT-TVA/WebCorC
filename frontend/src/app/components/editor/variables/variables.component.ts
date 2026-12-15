import { AfterViewInit, Component, OnDestroy, inject } from "@angular/core";

import { TreeService } from "../../../services/tree/tree.service";
import { MatInputModule } from "@angular/material/input";
import { MatButtonModule } from "@angular/material/button";
import { MatIconModule } from "@angular/material/icon";
import {
  AbstractControl,
  FormArray,
  FormBuilder,
  FormControl,
  FormGroup,
  FormsModule,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from "@angular/forms";
import { MatDividerModule } from "@angular/material/divider";
import { MatFormFieldModule } from "@angular/material/form-field";
import { MatListModule } from "@angular/material/list";
import { MatTooltipModule } from "@angular/material/tooltip";
import { IJavaVariable, JavaVariable } from "../../../types/JavaVariable";
import { FloatLabel } from "@openng/optimus-ui/floatlabel";
import { IconField } from "@openng/optimus-ui/iconfield";
import { InputIcon } from "@openng/optimus-ui/inputicon";
import { $dt } from "@openng/optimus-ui-themes";
import { InputText } from "@openng/optimus-ui/inputtext";
import { Subscription } from "rxjs";

/** Requires a variable declaration to consist of a type and a name */
function declarationValidator(
  control: AbstractControl,
): ValidationErrors | null {
  return JavaVariable.isValidDeclaration(control.value ?? "")
    ? null
    : { declaration: true };
}

/**
 * Component to edit the variables of the file.
 * Uses {@link TreeService} to manage and persist the variables
 * @link https://material.angular.io/components/form-field/overview
 * @link https://angular.dev/guide/forms/reactive-forms
 */
@Component({
  selector: "app-variables",
  imports: [
    FormsModule,
    MatButtonModule,
    MatDividerModule,
    MatFormFieldModule,
    MatInputModule,
    MatListModule,
    ReactiveFormsModule,
    MatIconModule,
    MatTooltipModule,
    FloatLabel,
    IconField,
    InputIcon,
    InputText,
  ],
  templateUrl: "./variables.component.html",
  standalone: true,
  styleUrl: "./variables.component.css",
})
export class VariablesComponent implements AfterViewInit, OnDestroy {
  private _fb = inject(FormBuilder);
  treeService = inject(TreeService);

  private isEmpty = true;
  /** The last value that could not be added because it is no valid declaration */
  private rejectedValue: string | undefined;
  private subscriptions: Subscription = new Subscription();
  /**
   * Forms Template
   */
  private _variables: FormGroup = this._fb.group({
    newVariable: new FormControl("", []),
    items: this._fb.array([]),
  });

  /** Inserted by Angular inject() migration for backwards compatibility */
  constructor(...args: unknown[]);

  public constructor() {}
  ngAfterViewInit(): void {
    this.importDiagramVariables();
    this.subscriptions.add(
      this.treeService.finalizeNotifier.subscribe(() => {
        if (this.treeService.rootFormula) {
          this.treeService.rootFormula.javaVariables = this.javaVariables;
        }
      }),
    );
  }

  ngOnDestroy(): void {
    this.subscriptions.unsubscribe();
  }

  public importDiagramVariables() {
    if (!this._variables.controls["items"].value) {
      return;
    }
    this.items.clear();
    this.treeService.variables.forEach((variable) => {
      const newVariable = this._fb.group({
        name: new FormControl(variable, [
          Validators.required,
          declarationValidator,
        ]),
      });
      this.items.push(newVariable);
    });
  }

  /**
   * Add new variable and check for duplicate variable names
   */
  public addVariable(): void {
    const value: string = this.variables.controls["newVariable"].value;

    if (!value) {
      return;
    }

    if (!JavaVariable.isValidDeclaration(value)) {
      this.rejectedValue = value;
      return;
    }

    if (!this.treeService.addVariable(value, "LOCAL")) {
      this.variables.controls["newVariable"].reset();
      return;
    }

    const variable = this._fb.group({
      name: new FormControl(value, [Validators.required, declarationValidator]),
    });

    this.items.push(variable);
    this.variables.controls["newVariable"].reset();
  }

  /**
   * Eventlistener triggered on pressing enter key in the form
   * @param event
   */
  public onEnter(event: Event) {
    event.preventDefault();
    this.addVariable();
  }

  /**
   * Eventlistener triggered on pressing deleting key in the form
   * @param event
   * @param i
   */
  public onDelete(event: Event, i: number) {
    event.preventDefault();
    this.removeVariable(i);
  }

  /**
   * Remove variables based on the index
   * @param index The index of the variable to remove
   */
  public removeVariable(index: number): void {
    this.treeService.removeVariables([this.items.at(index).value.name]);
    this.items.removeAt(index);
    this.treeService.markWholeTreeUnverified();
  }

  /**
   * Clear the form
   */
  public removeAllVariables(): void {
    this.treeService.removeAllVariables();
    this.items.clear();
    this.variables.controls["newVariable"].reset();
    this.treeService.markWholeTreeUnverified();
  }

  /**
   * Import variables on opening the file
   * @param variables the variables to import
   */
  public importVariables(variables: IJavaVariable[]) {
    for (const variable of variables) {
      const variableControl = this._fb.group({
        name: new FormControl(variable.toString(), [Validators.required]),
      });

      this.items.push(variableControl);
      this.treeService.addVariable(variable.name, variable.kind);
    }
  }

  public get items(): FormArray {
    return this.variables.controls["items"] as FormArray;
  }

  public get javaVariables() {
    return this.items
      .getRawValue()
      .map((value) => JavaVariable.fromDeclaration(value.name ?? "", "LOCAL"));
  }

  public get variables(): FormGroup {
    return this._variables;
  }

  public get dirtyState(): boolean {
    return !(
      this._variables.controls["newVariable"].value == null ||
      this._variables.controls["newVariable"].value == ""
    );
  }

  /** Whether the current input was rejected, until the user changes it */
  public get newVariableRejected(): boolean {
    return (
      !!this.rejectedValue &&
      this._variables.controls["newVariable"].value === this.rejectedValue
    );
  }

  protected readonly $dt = $dt;
}
