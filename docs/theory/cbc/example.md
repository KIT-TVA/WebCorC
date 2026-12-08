# 🏦 Practical Example: Transaction

This page shows how to build a small program with Correctness-by-Construction (CbC) in WebCorC. The example is a **transaction** on a bank account. Each step first explains the idea behind it and then shows how to do it in WebCorC.

The example uses four of the five basic [refinement rules](theory.md#refinement-rules): **sequence**, **assignment**, **selection**, and **skip**. It does not need the repetition rule.

!!! tip "Follow along"
    Open [corc.informatik.kit.edu](https://corc.informatik.kit.edu/) in Chrome, Edge, or Firefox and build the program while you read. If you get stuck, the finished program can be opened from the landing page via **Load Example → Transaction**.

---

## 📝 1. From Requirements to Specification

**Informal requirement.** A transaction adds an amount `x` to the account `balance`. The amount can be positive (deposit) or negative (withdrawal). A transaction must not take the balance below the overdraft `limit`. If it would, the transaction is rejected and the balance stays the same. Otherwise, the balance is updated.

**Formal specification.** CbC starts from a [Hoare triple](theory.md#specifications-and-hoare-triples) `{P} S {Q}`. Here, `S` is the abstract program we want to implement:

- **Precondition P:** We assume nothing about the starting state, so `P := true`.
- **Postcondition Q:** Q has to cover both cases: the transaction is accepted or it is rejected.

A first attempt could look like this:

```
S
pre  (P): true
post (Q): (balance + x >= limit  ->  balance = balance + x) &
          (balance + x <  limit  ->  balance = balance)
```

This is wrong. The postcondition is evaluated *after* the program has run, so `balance` already holds the new value. To refer to the value **before** execution, we use the JML keyword `\old`:

```
S
pre  (P): true
post (Q): (\old(balance) + x >= limit  ->  balance = \old(balance) + x) &
          (\old(balance) + x <  limit  ->  balance = \old(balance))
```

### 🖥️ In WebCorC: Create the Program and Enter the Hoare Triple

1. **Open the tool.** On the landing page, the central area ① lets you load examples, import files or projects, or open a project by its ID. Open the **project explorer** ② in the top-left corner.

    ![WebCorC landing page](../../figures/cbc-example/landing-page.png)

2. **Create a new diagram** via **New → Diagram file** in the project explorer. The program editor opens with a single **root element**. The root element is the initial Hoare triple.

3. **Enter the pre- and postcondition** in the root element. WebCorC uses JML syntax, so translate the logical operators as follows:

    | Logic | JML |
    |---|---|
    | ¬ | `!` |
    | = | `==` |
    | ∧ | `&&` |
    | ∨ | <code>&#124;&#124;</code> |
    | → | `==>` |
    | ↔ | `<==>` |
    | ≥, ≤ | `>=`, `<=` |
    | ∀ / ∃ | `\forall T v; (...)` / `\exists T v; (...)` |

    The postcondition in JML:

    ```java
    (\old(balance) + x >= limit ==> balance == \old(balance) + x) &&
    (\old(balance) + x <  limit ==> balance == \old(balance))
    ```

    The plus icon ③ in the middle of the element is used to refine the abstract statement `S`. We use it in the next step.

    ![Root element](../../figures/cbc-example/root-element.png)

4. **Declare the program variables.** In the **Global** tab on the right-hand side, add `int balance`, `int x`, and `int limit`.

    ![Program variables](../../figures/cbc-example/program-variables.png)

---

## 🔗 2. Sequence: Splitting the Problem

**Idea.** The postcondition has two cases, so the program will end with an `if`. To keep the guard and the branches simple, we first store the balance after the transaction in a temporary variable `newBalance`. That gives two steps: *compute `newBalance`*, then *decide*.

**Sequence rule:**

> `{P} S {Q}` can be refined to `{P} S1; S2 {Q}` iff there is an intermediate condition `M` such that `{P} S1 {M}` and `{M} S2 {Q}`.

`M` is the postcondition of `S1` and the precondition of `S2`. Here, it describes what `S1` sets up:

```
S  ⇝  S1; S2                         (Sequence)
intm (M): newBalance = balance + x
```

## ➡️ 3. Assignment: Computing the New Balance

**Assignment rule:**

> `{P} S {Q}` can be refined to `{P} x := E {Q}` iff `P ⇒ Q[x\E]`

`Q[x\E]` means: replace every `x` in `Q` with `E`. We refine `S1` into an assignment. It takes its pre- and postcondition from the sequence:

```
S1  ⇝  newBalance = balance + x;     (Assignment)
pre:  P = true
post: M = newBalance = balance + x
```

Side condition: `true ⇒ balance + x = balance + x`. This holds trivially.

!!! note
    The sequence rule has no side condition of its own. Its correctness follows once both `S1` and `S2` are proven against `M`.

### 🖥️ In WebCorC: Sequence, Assignment, and First Verification

1. **Apply the sequence rule.** Click the plus icon of the root element and choose the **sequence** symbol. The new sequence element ④ already shows the pre- and postcondition taken over from the root.
2. **Enter the intermediate condition** `newBalance == balance + x` in the central field ⑤.
3. **Declare `int newBalance`** in the **Global** tab. Every variable used in a condition must be declared.
4. **Apply the assignment rule.** Click the **left** plus icon of the sequence and choose `»`. The assignment element ⑥ appears with its conditions filled in from the sequence.
5. **Enter the assignment** `newBalance = balance + x;` ⑦. Write statements in Java syntax, because WebCorC exports Java code and KeY verifies Java.

    ![Refinement tree with sequence and assignment](../../figures/cbc-example/sequence-assignment.png)

6. **Verify the step.** Save the project in the project explorer, then click the **verify** button ⑧ in the assignment element. WebCorC proves the side conditions with [KeY](https://www.key-project.org/). The result is shown in the element itself. More details appear in the **Console** tab on the right.

---

## 🔀 4. Selection: Accept or Reject

**Idea.** `S2` distinguishes the two cases of `Q`.

**Selection rule:**

> `{P} S {Q}` can be refined to `{P} if G1 → S1 elseif … Gn → Sn fi {Q}` iff `P ⇒ G1 ∨ … ∨ Gn` and `{P ∧ Gi} Si {Q}` holds for all `i`.

The guards must together cover every state allowed by the precondition. Each branch then has to establish `Q`, and it may assume its own guard. Guards are checked in order, and the first one that is true selects the branch.

```
S2  ⇝  if GA then SA elseif GB then SB fi       (Selection)
guard A (GA): newBalance >= limit
guard B (GB): newBalance <  limit
```

`GA ∨ GB` is always true, so the first side condition holds.

## ✅ 5. Filling the Branches: Assignment and Skip

**Branch A: the transaction is accepted.** We apply the assignment rule again:

```
SA  ⇝  balance = newBalance;                    (Assignment)
pre:  M ∧ GA = newBalance = balance + x ∧ newBalance >= limit
post: Q
```

**Branch B: the transaction is rejected.** Nothing should change, so we use the **skip rule**:

> `{P} S {Q}` can be refined to `{P} skip {Q}` iff `P ⇒ Q`

```
SB  ⇝  skip                                     (Skip)
pre:  M ∧ GB = newBalance = balance + x ∧ newBalance < limit
post: Q
```

Now no abstract statement is left. Once the side conditions of all refinements are proven, the program is **correct by construction** with respect to its specification.

### 🖥️ In WebCorC: Selection, Branches, Verification, and Code Generation

1. **Apply the selection rule.** Click the **right** plus icon of the sequence and choose the **selection** symbol ⑨.
2. **Add the guards.** Use the plus icon inside the selection to add a second guard. Then enter `newBalance >= limit` and `newBalance < limit` ⑩.
3. **Refine the branches.** For the first guard, apply the **assignment** rule ⑪. For the second guard, apply the **skip** rule ⑫. Each branch precondition is the selection's precondition joined with its guard. WebCorC fills this in for you.
4. **Enter the assignment** `balance = newBalance;` in the new assignment element ⑬. The skip element needs no input.

    ![Complete refinement tree of the transaction algorithm](../../figures/cbc-example/transaction-tree.png)

5. **Verify the whole program.** Save the project and click **Verify** in the top-right corner. This proves every refinement step at once. Each element shows its result, and failed proofs are explained in the **Console** tab.
6. **Generate code.** Once everything is verified, click **Generate code** in the top-right corner to export the program as Java. Use **Share** to pass the project on to others.

---

## 🧾 Summary

| Step | Abstract statement | Rule | Result |
|---|---|---|---|
| 1 | `S` | Sequence | `S1; S2` with `M: newBalance == balance + x` |
| 2 | `S1` | Assignment | `newBalance = balance + x;` |
| 3 | `S2` | Selection | `if newBalance >= limit → SA elseif newBalance < limit → SB fi` |
| 4 | `SA` | Assignment | `balance = newBalance;` |
| 5 | `SB` | Skip | `skip` |

Each step was checked on its own. If a proof fails, you know exactly which refinement to look at. Post-hoc verification gives you only one large proof for the whole program.

A more advanced example, **Bubblesort**, also uses the repetition rule with loop invariants and variants. It is available via **Load Example → Bubblesort**.