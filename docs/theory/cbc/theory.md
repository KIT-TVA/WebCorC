# 🏗️ Correctness-by-Construction

Correctness-by-Construction (CbC) is a way to build provably correct programs step by step. You start from a formal specification and turn it into code by applying **refinement rules**. Each rule application can be verified on its own. You therefore get feedback on correctness while you build the program, not only once it is finished.

## 🔍 Post-hoc Verification vs. CbC

**Program verification** proves that a program behaves correctly with respect to its specification, for *all* possible inputs. Testing only checks a finite number of cases. This matters most in safety-critical areas such as healthcare, automotive, or finance.

Usually, verification is done **post-hoc**: the program is implemented first and then proven against its specification, for example by model checking or deductive verification. If the proof fails, the error can be anywhere in the implementation or in the specification. Finding it can be hard, depending on the size of the program and on how much feedback the verifier gives. Developers then fix, re-run, and repeat until the proof succeeds. This often turns into trial and error.

**CbC** avoids this loop. You write the specification **first**. Then you derive the implementation from it using small, correctness-preserving refinement steps. Each refinement rule comes with **side conditions** that say when the rule may be applied. Checking these side conditions after each step yields small, local proof tasks. If one fails, you know exactly which step to look at.

![Post-hoc verification process (a) and CbC process (b)](../../figures/cbc-theory/verification-processes.png)

*Post-hoc verification (a) and CbC (b). Dashed arrows mean going back to an artifact after a failed verification.*

## 📜 Background

Dijkstra first described the idea of building a program from its specification. He compared it to how developers naturally write new programs, though his starting point was an informal intention rather than a formal specification. Back introduced the first **refinement calculus** for constructing provably correct programs in 1981. Morgan later formalized refinement for programs written in Dijkstra's **Guarded Command Language (GCL)**.

The CbC approach used in WebCorC was proposed by **Kourie and Watson** in 2012. It focuses on applicability and usability: each refinement rule maps one-to-one to a GCL instruction. GCL has six instructions, and CbC uses five of them. The missing one is the *chaotic command* ("do anything"). It does not need to terminate and describes failing behavior, so it is not part of CbC.

GCL is an imperative language that cannot be compiled and run directly. It can be translated into languages such as Java, C, or C++. WebCorC uses Java syntax for statements and exports Java code.

**Syntax of GCL** (the part used in CbC):

```
P ::= skip
    | x := E
    | P1 ; P2
    | if (G1 → S1) P1 elseif (G2 → S2) P2 elseif ... fi
    | do (G → S) P od
```

Here, `x` is a program variable, `E` is an expression over the program variables, `G` are guards, and `P` are GCL programs.

## 🧾 Specifications and Hoare Triples

CbC uses **first-order logic** for specifications. Atomic formulas over the program variables can be combined with the connectives ∧, ∨, ⇒, ⇔, ¬ and the quantifiers ∀, ∃. In WebCorC, specifications are written in the syntax of the Java Modeling Language (JML).

A specification is a **contract** made of a precondition **P** and a postcondition **Q**. Together with the abstract program **S**, it forms a **Hoare triple** **{P} S {Q}**:

> If precondition **P** holds before executing **S**, then **S** terminates and postcondition **Q** holds afterwards.

CbC establishes **total correctness**: the program meets its specification *and* terminates. Partial correctness would only require **Q** to hold *if* the program terminates.

To refer to the value a variable had **before** execution, postconditions use the JML keyword `\old`, e.g. `balance == \old(balance) + x`.

The initial Hoare triple describes the whole program. Each refinement step replaces an abstract statement with a programming construct and creates **new Hoare triples** for the smaller parts that remain. This continues until no abstract statement is left.

## ↪️ Refinement Rules

CbC has five basic refinement rules, one for each GCL instruction. Each rule comes with side conditions that must hold for the rule to be applied soundly. Their soundness can be shown by weakest-precondition reasoning. For a step-by-step construction of a program with these rules, see the [practical example](example.md).

- **Skip** | *{P} S {Q} can be refined to {P} skip {Q} iff P ⇒ Q*  
    The abstract statement S is refined to the empty statement. Skip does not change the program state, so the precondition P must already imply the postcondition Q.
- **Assignment** | *{P} S {Q} can be refined to {P} x := E {Q} iff P ⇒ Q[x\E]*  
    An expression E of type T is assigned to a variable x of the same type. The precondition P must imply the postcondition Q in which every occurrence of x is replaced by E. Several assignments can also be combined in a single refinement step.
- **Sequence** | *{P} S {Q} can be refined to {P} S<sub>1</sub> ; S<sub>2</sub> {Q} iff there is an intermediate condition M such that {P} S<sub>1</sub> {M} and {M} S<sub>2</sub> {Q}*  
    The abstract statement S is split into two abstract statements S<sub>1</sub> and S<sub>2</sub> that run one after the other. The intermediate condition M must hold after S<sub>1</sub> and before S<sub>2</sub>. It is the postcondition of S<sub>1</sub> and the precondition of S<sub>2</sub>. The rule has no side condition of its own: correctness follows from proving the refinements of S<sub>1</sub> and S<sub>2</sub>.
- **Selection** | *{P} S {Q} can be refined to {P} if G<sub>1</sub> → S<sub>1</sub> elseif ... G<sub>n</sub> → S<sub>n</sub> fi {Q} iff P ⇒ G<sub>1</sub> ∨ ... ∨ G<sub>n</sub> and {P ∧ G<sub>i</sub>} S<sub>i</sub> {Q} holds for all i*  
    The abstract statement S is refined into a finite, non-empty set of branches, each with a guard G<sub>i</sub>. Guards are evaluated in order, and the first guard that is true selects the branch. The precondition must imply that at least one guard holds. Each branch S<sub>i</sub> must establish Q, assuming P and its guard G<sub>i</sub>.
- **Repetition** | *{P} S {Q} can be refined to {P} do [I, V] G → L od {Q} iff P ⇒ I and I ∧ ¬G ⇒ Q and {I ∧ G} L {I} and {I ∧ G ∧ V = V<sub>0</sub>} L {I ∧ 0 ≤ V ∧ V < V<sub>0</sub>}*  
    The abstract statement S is refined to a while-loop: the loop body L runs as long as the guard G is true. You provide a **loop invariant** I and a **variant** V. The side conditions are:
    - P implies I, so the invariant holds before the first iteration.
    - I together with ¬G implies Q, so the postcondition holds when the loop ends.
    - L preserves I.
    - V strictly decreases in every iteration (V<sub>0</sub> is its value before the iteration) and is bounded below by zero. This guarantees termination.
