import { Injectable, inject } from "@angular/core";
import { ProjectPredicate } from "../../types/ProjectPredicate";
import {
  GENERATED_PREDICATES_URN,
  predicatesToKeY,
} from "./predicates-to-key";
import { ProjectService } from "../project/project.service";

@Injectable({
  providedIn: "root",
})
export class PredicateService {
  private projectService = inject(ProjectService);

  private predicates: ProjectPredicate[] = [];

  /** Inserted by Angular inject() migration for backwards compatibility */
  constructor(...args: unknown[]);
  constructor() {
    const projectService = this.projectService;

    this.predicates = projectService.getPredicates();
    this.idCounter =
      this.predicates
        .map((p) => parseInt(p.id))
        .reduce((prev, current) => {
          return Math.max(prev, current);
        }, -1) + 1;
  }
  private idCounter = 0;
  public getPredicates() {
    return this.predicates;
  }

  public retrievePredicates() {
    this.predicates = this.projectService.getPredicates();
    this.idCounter =
      this.predicates
        .map((p) => parseInt(p.id))
        .reduce((prev, current) => {
          return Math.max(prev, current);
        }, -1) + 1;
  }

  public addPredicate() {
    const newPredicate: ProjectPredicate = {
      id: String(this.idCounter),
      name: "predicate " + this.idCounter,
      definition: "",
      signature: "",
    };
    this.idCounter++;
    this.predicates.push(newPredicate);
    this.projectService.savePredicates(this.predicates);
    return newPredicate;
  }

  public removePredicate(predicate: ProjectPredicate) {
    this.predicates = this.predicates.filter((p) => p.id != predicate.id);
    this.projectService.savePredicates(this.predicates);
  }

  public save() {
    this.projectService.savePredicates(this.predicates);
  }

  public exportPredicates(): string {
    const result = predicatesToKeY(this.predicates);
    if (!this.projectService.findByUrn("include")) {
      this.projectService.addDirectory("", "include");
    }
    if (!this.projectService.findByUrn(GENERATED_PREDICATES_URN)) {
      this.projectService.addFile("include", "generatedPredicates", "key");
    }
    this.projectService.syncLocalFileContent(GENERATED_PREDICATES_URN, result);
    return result;
  }
}
