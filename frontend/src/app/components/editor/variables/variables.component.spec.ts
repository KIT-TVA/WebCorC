import { ComponentFixture, TestBed } from '@angular/core/testing';

import { VariablesComponent } from './variables.component';
import { TreeService } from '../../../services/tree/tree.service';
import { LocalCBCFormula } from '../../../types/CBCFormula';
import { Condition } from '../../../types/condition/condition';
import { IJavaVariable } from '../../../types/JavaVariable';
import { RootStatement } from '../../../types/statements/root-statement';
import { provideAnimations } from '@angular/platform-browser/animations';

describe('VariablesComponent', () => {
  let component: VariablesComponent;
  let fixture: ComponentFixture<VariablesComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [VariablesComponent],
      providers: [provideAnimations()]
    })
    .compileComponents();
    
    fixture = TestBed.createComponent(VariablesComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  function load(variables: Partial<IJavaVariable>[]): LocalCBCFormula {
    const formula = new LocalCBCFormula(
      'test',
      new RootStatement('root', new Condition('true'), new Condition('true'), undefined),
      variables as IJavaVariable[],
    );
    TestBed.inject(TreeService).setFormula(formula, 'test.diagram');
    component.importDiagramVariables();
    fixture.detectChanges();
    return formula;
  }

  function add(value: string) {
    component.variables.controls['newVariable'].setValue(value);
    component.addVariable();
    fixture.detectChanges();
  }

  const shown = () => component.items.getRawValue().map((item) => item.name);
  const stored = (formula: LocalCBCFormula) =>
    formula.javaVariables.map(({ type, name }) => ({ type, name }));
  const text = () => fixture.nativeElement.textContent as string;

  it('should show type and name and keep inline edits', () => {
    const formula = load([{ type: 'int[]', name: 'A', kind: 'LOCAL' }]);
    expect(shown()).toEqual(['int[] A']);

    component.items.at(0).get('name')!.setValue('long[] B');
    TestBed.inject(TreeService).finalizeStatements();
    expect(stored(formula)).toEqual([{ type: 'long[]', name: 'B' }]);
  });

  it('should split the variables of old diagrams on load', () => {
    const formula = load([
      { name: 'int i', kind: 'LOCAL' },
      { name: 'int j', kind: 'LOCAL' },
    ]);
    expect(shown()).toEqual(['int i', 'int j']);
    expect(stored(formula)).toEqual([
      { type: 'int', name: 'i' },
      { type: 'int', name: 'j' },
    ]);
  });

  it('should keep and flag old variables without a valid type', () => {
    const formula = load([
      { name: 'x', kind: 'LOCAL' },
      { name: 'final int y', kind: 'LOCAL' },
    ]);
    expect(shown()).toEqual(['x', 'final int y']);
    expect(text()).toContain('Enter a type and a name');

    component.items.at(0).get('name')!.setValue('int x');
    TestBed.inject(TreeService).finalizeStatements();
    expect(stored(formula)).toEqual([
      { type: 'int', name: 'x' },
      { type: '', name: 'final int y' },
    ]);
  });

  it('should reject a new variable without a type and show a hint', () => {
    load([]);
    add('x');
    expect(shown()).toEqual([]);
    expect(component.variables.controls['newVariable'].value).toBe('x');
    expect(text()).toContain('Enter a type and a name');

    add('int x');
    expect(shown()).toEqual(['int x']);
    expect(text()).not.toContain('Enter a type and a name');
  });
});
