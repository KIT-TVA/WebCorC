/**
 * Verifies every example program from the "Load example" dialog against a running backend.
 *
 * For each example it does what the app does when a user loads the example and clicks "Verify":
 *   1. create a project,
 *   2. upload include/generatedPredicates.key generated from the example's predicates,
 *   3. POST each diagram to /editor/verify and poll /editor/jobs/{id} until the job is done.
 * The script exits with code 1 unless every diagram of every example is proven.
 *
 * Usage:  npm run verify-examples              (backend at http://localhost:8080)
 *         API_URL=http://host:8080 npm run verify-examples
 *         EXAMPLES=LinearSearch,MaxElement npm run verify-examples   (only run some examples)
 */
import { appendFileSync } from "node:fs";
import { EXAMPLE_PROGRAMS, ExampleProgram } from "../src/app/examples/example-programs";
import {
  ApiDiagramFile,
  LocalDiagramFile,
  LocalDirectory,
} from "../src/app/services/project/types/api-elements";
import { CbcFormulaMapperService } from "../src/app/services/project/mapper/cbc-formula-mapper.service";
import {
  GENERATED_PREDICATES_URN,
  predicatesToKeY,
} from "../src/app/services/predicates/predicates-to-key";

const API_URL = (process.env["API_URL"] ?? "http://localhost:8080").replace(/\/$/, "");
/** Maximum time a single diagram may take to verify. */
const JOB_TIMEOUT_MS = Number(process.env["JOB_TIMEOUT_MS"] ?? 15 * 60 * 1000);
const POLL_INTERVAL_MS = 2000;

const mapper = new CbcFormulaMapperService();

interface DiagramResult {
  example: string;
  diagram: string;
  proven: boolean;
  seconds: number;
  /** Names of statements KeY could not prove, or an error message. */
  details: string[];
}

interface ProvableNode {
  name?: string;
  isProven?: boolean;
  [key: string]: unknown;
}

async function request(path: string, init?: RequestInit): Promise<Response> {
  const response = await fetch(API_URL + path, init);
  return response;
}

async function expectOk(response: Response, action: string): Promise<Response> {
  if (!response.ok) {
    throw new Error(`${action} failed: HTTP ${response.status} ${await response.text()}`);
  }
  return response;
}

async function createProject(name: string): Promise<string> {
  const response = await expectOk(
    await request("/projects", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name }),
    }),
    `Creating project "${name}"`,
  );
  return ((await response.json()) as { id: string }).id;
}

async function uploadTextFile(projectId: string, urn: string, content: string) {
  const form = new FormData();
  form.append("fileUpload", new Blob([content], { type: "text/plain" }), urn);
  await expectOk(
    await request(`/projects/${projectId}/files/${urn}`, { method: "POST", body: form }),
    `Uploading ${urn}`,
  );
}

async function deleteProject(projectId: string) {
  try {
    await request(`/projects/${projectId}`, { method: "DELETE" });
  } catch {
    // Cleanup is best effort; the CI backend is thrown away afterwards anyway.
  }
}

/** All diagram files of an example project, searched recursively. */
function diagramsOf(directory: LocalDirectory): LocalDiagramFile[] {
  return directory.content.flatMap((inode) => {
    if (inode instanceof LocalDirectory) return diagramsOf(inode);
    if (inode instanceof LocalDiagramFile) return [inode];
    return [];
  });
}

/** Names of all statements in the verified formula that are not proven. */
function unprovenStatements(node: unknown, path: string[] = []): string[] {
  if (Array.isArray(node)) return node.flatMap((child) => unprovenStatements(child, path));
  if (!node || typeof node !== "object") return [];
  const statement = node as ProvableNode;
  const isStatement = typeof statement["type"] === "string" && "isProven" in statement;
  const ownPath = isStatement && statement.name ? [...path, statement.name] : path;
  const children = Object.entries(statement)
    .filter(([key]) => key !== "preCondition" && key !== "postCondition")
    .flatMap(([, value]) => unprovenStatements(value, ownPath));
  return isStatement && statement.isProven === false ? [ownPath.join(" > "), ...children] : children;
}

async function waitForJob(jobId: string): Promise<ProvableNode> {
  const deadline = Date.now() + JOB_TIMEOUT_MS;
  while (Date.now() < deadline) {
    const response = await request(`/editor/jobs/${jobId}`);
    if (response.ok) {
      return (await response.json()) as ProvableNode;
    }
    // The backend answers 500 "job not finished" while the job is still running.
    await response.text();
    await new Promise((resolve) => setTimeout(resolve, POLL_INTERVAL_MS));
  }
  throw new Error(`Verification did not finish within ${JOB_TIMEOUT_MS / 1000}s`);
}

async function verifyDiagram(
  example: ExampleProgram,
  diagram: LocalDiagramFile,
  projectId: string,
): Promise<DiagramResult> {
  const start = Date.now();
  const result: DiagramResult = {
    example: example.name,
    diagram: diagram.urn,
    proven: false,
    seconds: 0,
    details: [],
  };
  try {
    // In the app, a loaded example is stored and then opened in the editor, which runs it through
    // importFormula (e.g. turning missing renamings into []). Do the same round trip here, then
    // build the same request body as NetworkJobService.verify().
    const opened = mapper.importFormula(mapper.exportFormula(diagram.content));
    const body = new ApiDiagramFile("", mapper.exportFormula(opened), "file").content;
    // The backend expects predicates in the CBC formula payload (as the app does via
    // NetworkJobService.verify() → content.predicates = this.predicateService.getPredicates()).
    if (example.predicates && example.predicates.length > 0) {
      body.predicates = example.predicates;
    }

    const response = await expectOk(
      await request(`/editor/verify?projectId=${encodeURIComponent(projectId)}`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body),
      }),
      "Starting verification",
    );
    const jobId = ((await response.json()) as string).toString();
    const formula = await waitForJob(jobId);
    result.proven = formula.isProven === true;
    if (!result.proven) {
      const unproven = unprovenStatements(formula["statement"]);
      result.details = unproven.length > 0 ? unproven.map((s) => `not proven: ${s}`) : ["formula not proven"];
    }
  } catch (error) {
    result.details = [error instanceof Error ? error.message : String(error)];
  }
  result.seconds = Math.round((Date.now() - start) / 1000);
  return result;
}

async function verifyExample(example: ExampleProgram): Promise<DiagramResult[]> {
  const diagrams = diagramsOf(example.project);
  const projectId = await createProject(`ci-example-${example.name}`);
  try {
    if (example.predicates && example.predicates.length > 0) {
      await uploadTextFile(projectId, GENERATED_PREDICATES_URN, predicatesToKeY(example.predicates));
    }
    const results: DiagramResult[] = [];
    // Sequentially, so the KeY runs don't compete for the CI runner's CPU.
    for (const diagram of diagrams) {
      console.log(`  verifying ${diagram.urn} ...`);
      const result = await verifyDiagram(example, diagram, projectId);
      console.log(`  ${result.proven ? "PROVEN" : "FAILED"} ${diagram.urn} (${result.seconds}s)`);
      result.details.forEach((detail) => console.log(`    ${detail}`));
      results.push(result);
    }
    return results;
  } finally {
    await deleteProject(projectId);
  }
}

function writeSummary(results: DiagramResult[]) {
  const summaryFile = process.env["GITHUB_STEP_SUMMARY"];
  if (!summaryFile) return;
  const passed = results.filter((r) => r.proven).length;
  let summary = `## Example verification: ${passed}/${results.length} proven\n\n`;
  summary += "| Example | Diagram | Result | Time | Details |\n|---|---|---|---|---|\n";
  for (const r of results) {
    const details = r.details.join("<br>").replace(/\|/g, "\\|");
    summary += `| ${r.example} | ${r.diagram} | ${r.proven ? "✅ proven" : "❌ failed"} | ${r.seconds}s | ${details} |\n`;
  }
  appendFileSync(summaryFile, summary);
}

async function main() {
  const only = process.env["EXAMPLES"]?.split(",").map((s) => s.trim()).filter(Boolean);
  const examples = only ? EXAMPLE_PROGRAMS.filter((e) => only.includes(e.name)) : EXAMPLE_PROGRAMS;
  if (examples.length === 0) {
    console.error("No examples selected.");
    process.exit(1);
  }

  console.log(`Verifying ${examples.length} example(s) against ${API_URL}`);
  const results: DiagramResult[] = [];
  for (const example of examples) {
    console.log(`\n${example.name}`);
    try {
      results.push(...(await verifyExample(example)));
    } catch (error) {
      const message = error instanceof Error ? error.message : String(error);
      console.log(`  FAILED: ${message}`);
      results.push({ example: example.name, diagram: "-", proven: false, seconds: 0, details: [message] });
    }
  }

  writeSummary(results);
  const failed = results.filter((r) => !r.proven);
  console.log(`\n${results.length - failed.length}/${results.length} diagram(s) proven.`);
  if (failed.length > 0) {
    console.error(`Not proven: ${failed.map((r) => `${r.example}/${r.diagram}`).join(", ")}`);
    process.exit(1);
  }
}

main().catch((error) => {
  console.error(error);
  process.exit(1);
});
