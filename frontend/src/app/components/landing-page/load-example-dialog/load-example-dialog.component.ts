import { Component, inject } from "@angular/core";
import { Listbox } from "@openng/optimus-ui/listbox";
import { Button } from "@openng/optimus-ui/button";
import {
  DynamicDialogConfig,
  DynamicDialogRef,
} from "@openng/optimus-ui/dynamicdialog";
import { FormsModule } from "@angular/forms";
import { ProjectService } from "../../../services/project/project.service";
import {
  EXAMPLE_PROGRAMS,
  ExampleProgram,
} from "../../../examples/example-programs";

export type { ExampleProgram } from "../../../examples/example-programs";

@Component({
  selector: "app-load-example-dialog",
  imports: [Listbox, Button, FormsModule],
  templateUrl: "./load-example-dialog.component.html",
  styleUrl: "./load-example-dialog.component.css",
  standalone: true,
})
export class LoadExampleDialogComponent {
  ref = inject(DynamicDialogRef);
  config = inject(DynamicDialogConfig);
  projectService = inject(ProjectService);

  selectedExample: ExampleProgram | null = null;

  /** Inserted by Angular inject() migration for backwards compatibility */
  constructor(...args: unknown[]);

  constructor() {}

  public readonly EXAMPLE_PROGRAMS: ExampleProgram[] = EXAMPLE_PROGRAMS;
}
